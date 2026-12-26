import { spawn, spawnSync, type ChildProcess } from "node:child_process";
import { randomBytes } from "node:crypto";

import { GenericContainer, Wait, type StartedTestContainer } from "testcontainers";

import { ADMIN_EMAIL, BACKEND_PORT, FRONTEND_URL } from "./stack";

const MAIL_API_PORT = 8080;
const SMTP_PORT = 3025;

async function waitForBackend(backend: ChildProcess): Promise<void> {
  const deadline = Date.now() + 180_000;
  while (Date.now() < deadline) {
    if (backend.exitCode !== null) throw new Error("The backend stopped before it was ready");
    try {
      const response = await fetch(`http://localhost:${BACKEND_PORT}/api/health`);
      if (response.ok) return;
    } catch {
      // not listening yet
    }
    await new Promise((resolve) => setTimeout(resolve, 1000));
  }
  throw new Error("The backend did not become ready in time");
}

function stop(backend: ChildProcess): void {
  if (backend.pid === undefined) return;
  if (process.platform === "win32") spawnSync("taskkill", ["/pid", String(backend.pid), "/T", "/F"]);
  else process.kill(-backend.pid, "SIGTERM");
}

export default async function globalSetup(): Promise<() => Promise<void>> {
  const postgres: StartedTestContainer = await new GenericContainer("postgres:16-alpine")
    .withEnvironment({ POSTGRES_DB: "jee", POSTGRES_USER: "jee", POSTGRES_PASSWORD: "jee-e2e" })
    .withExposedPorts(5432)
    .withWaitStrategy(Wait.forLogMessage(/ready to accept connections/, 2))
    .start();
  const mail: StartedTestContainer = await new GenericContainer("greenmail/standalone:2.1.3")
    .withEnvironment({
      GREENMAIL_OPTS: "-Dgreenmail.setup.test.smtp -Dgreenmail.hostname=0.0.0.0 -Dgreenmail.auth.disabled",
    })
    .withExposedPorts(SMTP_PORT, MAIL_API_PORT)
    .withWaitStrategy(Wait.forListeningPorts())
    .start();

  const adminPassword = randomBytes(12).toString("base64url");
  process.env.E2E_POSTGRES_ID = postgres.getId();
  process.env.E2E_MAIL_API = `http://${mail.getHost()}:${mail.getMappedPort(MAIL_API_PORT)}`;
  process.env.E2E_ADMIN_PASSWORD = adminPassword;

  const backend = spawn("mvn", ["-f", "../backend/pom.xml", "-q", "-B", "spring-boot:run"], {
    shell: true,
    detached: process.platform !== "win32",
    stdio: "ignore",
    env: {
      ...process.env,
      SERVER_PORT: String(BACKEND_PORT),
      DATABASE_URL: `jdbc:postgresql://${postgres.getHost()}:${postgres.getMappedPort(5432)}/jee`,
      DATABASE_USERNAME: "jee",
      DATABASE_PASSWORD: "jee-e2e",
      MAIL_HOST: mail.getHost(),
      MAIL_PORT: String(mail.getMappedPort(SMTP_PORT)),
      CONSENT_MAIL_FROM: "noreply@jee.example",
      CONSENT_LINK_BASE_URL: `${FRONTEND_URL}/consent`,
      ADMIN_EMAIL,
      ADMIN_PASSWORD: adminPassword,
    },
  });
  try {
    await waitForBackend(backend);
  } catch (failure) {
    stop(backend);
    await Promise.all([postgres.stop(), mail.stop()]);
    throw failure;
  }

  return async () => {
    stop(backend);
    await Promise.all([postgres.stop(), mail.stop()]);
  };
}
