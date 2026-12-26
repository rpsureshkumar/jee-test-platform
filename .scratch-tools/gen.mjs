// Emits question YAML files for adv-2026-p2 from data modules (mat.mjs, phy.mjs, che.mjs).
import fs from "fs";
const SUBJ = { mat: "Mathematics", phy: "Physics", che: "Chemistry" };
const DIR = { mat: "mathematics", phy: "physics", che: "chemistry" };
const section = (n) => (n <= 4 ? 1 : n <= 9 ? 2 : n <= 14 ? 3 : 4);
const type = (n) => (n <= 4 ? "single" : n <= 9 ? "multiple" : "numerical");
const sq = (s) => `'${String(s).replace(/'/g, "''")}'`;
const block = (s, ind = "  ") => "|\n" + s.trim().split("\n").map((l) => (l ? ind + l : "")).join("\n");

for (const code of ["mat", "phy", "che"]) {
  const { default: qs } = await import(`./${code}.mjs`);
  for (const q of qs) {
    const n = q.n, nn = String(n).padStart(2, "0"), id = `adv-2026-p2-${code}-${nn}`;
    const t = type(n);
    const out = [];
    out.push(`id: ${id}`, `subject: ${SUBJ[code]}`, `chapter: ${q.ch}`, `topic: ${q.tp}`, `type: ${t}`,
      `difficulty: ${q.d}`, `difficulty_reason: ${sq(q.dr)}`, `status: draft`, `source:`,
      `  kind: past_paper`, `  exam: JEE Advanced`, `  year: 2026`, `  date: '2026-05-17'`, `  shift: null`,
      `  paper: 2`, `  section: ${section(n)}`, `  question_number: ${n}`,
      `  file: sources/jee-advanced/2026/2026_2_English.pdf`, `  page: ${q.pg}`,
      `  answer_key_file: sources/jee-advanced/2026/2026_2_English.pdf`);
    out.push(q.para ? `paragraph: ${block(q.para)}` : `paragraph: null`);
    out.push(`stem: ${block(q.stem)}`);
    if (q.media?.length) {
      out.push(`media:`);
      for (const [file, alt] of q.media) out.push(`- file: media/${file}`, `  alt: ${sq(alt)}`);
    } else out.push(`media: []`);
    if (t !== "numerical") {
      out.push(`options:`);
      q.opts.forEach((o, i) => out.push(`- key: ${"ABCD"[i]}`, `  text: ${sq(o)}`));
    }
    out.push(`answer:`, `  key_text: ${sq(q.key)}`, `  status: ${q.status || "ok"}`);
    if (t === "numerical") {
      if (q.range) out.push(`  accepted: []`, `  range: {min: ${q.range[0]}, max: ${q.range[1]}}`);
      else out.push(`  accepted:`, ...q.acc.map((a) => `  - ${a}`), `  range: null`);
    } else {
      const acc = q.acc || [q.key.split("")];
      out.push(`  accepted:`, ...acc.map((c) => `  - [${c.join(", ")}]`), `  range: null`);
    }
    out.push(`  integer: false`, `checked_by: null`, `solution: ${block(q.sol)}`,
      `original: ${q.orig ? block(q.orig) : "null"}`, `variant_of: null`, "");
    const dir = `question-bank/${DIR[code]}/${q.ch}`;
    fs.mkdirSync(dir, { recursive: true });
    fs.writeFileSync(`${dir}/${id}.yaml`, out.join("\n"));
  }
  console.log(code, qs.length);
}
