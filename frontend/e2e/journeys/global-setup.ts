import { spawn, type ChildProcess } from "node:child_process";
import { readdirSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { PostgreSqlContainer, type StartedPostgreSqlContainer } from "@testcontainers/postgresql";
import { ADMIN_EMAIL, ADMIN_PASSWORD, BACKEND_URL } from "./support";

const BACKEND_DIR = fileURLToPath(new URL("../../../backend/target/", import.meta.url));
const STARTUP_TIMEOUT_MS = 120_000;

function findJar(): string {
  const jar = readdirSync(BACKEND_DIR, { withFileTypes: true }).find(
    (entry) => entry.isFile() && /^backend-.*\.jar$/.test(entry.name) && !entry.name.endsWith(".original"),
  );
  if (!jar) throw new Error(`No backend jar in ${BACKEND_DIR}. Run "mvn -f backend/pom.xml package -DskipTests" first.`);
  return BACKEND_DIR + jar.name;
}

async function startDatabase(): Promise<StartedPostgreSqlContainer> {
  try {
    return await new PostgreSqlContainer("postgres:16-alpine").start();
  } catch (error) {
    // Failing here, instead of skipping, keeps a CI run without Docker from passing without running the journeys.
    throw new Error(`The journeys need Docker to start PostgreSQL, and it could not be started: ${String(error)}`);
  }
}

async function waitUntilUp(backend: ChildProcess, output: () => string): Promise<void> {
  const deadline = Date.now() + STARTUP_TIMEOUT_MS;
  while (Date.now() < deadline) {
    if (backend.exitCode !== null) throw new Error(`The backend stopped during start-up:\n${output()}`);
    try {
      // Signed out, the session check answers 401, which shows the server is up and wired to the database.
      const response = await fetch(`${BACKEND_URL}/api/auth/me`);
      if (response.status === 401) return;
    } catch {
      // Not listening yet.
    }
    await new Promise((resolve) => setTimeout(resolve, 500));
  }
  throw new Error(`The backend did not start within ${STARTUP_TIMEOUT_MS / 1000} seconds:\n${output()}`);
}

export default async function globalSetup(): Promise<() => Promise<void>> {
  const jar = findJar();
  const database = await startDatabase();
  // The take-a-test journeys seed papers directly in the database, through psql in the container.
  process.env.JOURNEYS_POSTGRES_ID = database.getId();
  process.env.JOURNEYS_POSTGRES_USER = database.getUsername();
  process.env.JOURNEYS_POSTGRES_DB = database.getDatabase();
  const backend = spawn("java", ["-jar", jar], {
    env: {
      ...process.env,
      DATABASE_URL: `jdbc:postgresql://${database.getHost()}:${database.getPort()}/${database.getDatabase()}`,
      DATABASE_USERNAME: database.getUsername(),
      DATABASE_PASSWORD: database.getPassword(),
      ADMIN_EMAIL,
      ADMIN_PASSWORD,
      ADMIN_DISPLAY_NAME: "Journey Admin",
      // A clock the live test journeys can move, and an auto-submit job that runs every second so that
      // reaching a test's end shows its effect at once.
      SPRING_PROFILES_ACTIVE: "test-clock",
      APP_ATTEMPTS_AUTO_SUBMIT_INTERVAL: "PT1S",
    },
    stdio: ["ignore", "pipe", "pipe"],
  });
  let log = "";
  const keep = (chunk: Buffer) => {
    log = (log + chunk.toString()).slice(-8000);
  };
  backend.stdout?.on("data", keep);
  backend.stderr?.on("data", keep);

  try {
    await waitUntilUp(backend, () => log);
  } catch (error) {
    backend.kill();
    await database.stop();
    throw error;
  }

  return async () => {
    backend.kill();
    await database.stop();
  };
}
