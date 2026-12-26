// Checks the generated adv-2026-p2 data: syllabus topics, media files, $ and brace balance, counts.
import fs from "fs";
const SUBJ = { mat: "Mathematics", phy: "Physics", che: "Chemistry" };
const syl = {}; let cur;
for (const line of fs.readFileSync("question-bank/templates/syllabus-chapters.yaml", "utf8").split("\n")) {
  let m;
  if ((m = line.match(/^(\w+):\s*$/))) syl[(cur = m[1])] = {};
  else if ((m = line.match(/^  ([a-z-]+): \[(.*)\]/))) syl[cur][m[1]] = m[2].split(",").map((s) => s.trim());
}
const problems = []; let count = 0;
for (const code of Object.keys(SUBJ)) {
  const { default: qs } = await import(`./${code}.mjs`);
  for (const q of qs) {
    count++;
    const tag = `${code}-${q.n}`;
    if (!(syl[SUBJ[code]][q.ch] || []).includes(q.tp)) problems.push(`${tag}: ${q.ch}/${q.tp} not in syllabus`);
    for (const [f] of q.media || []) if (!fs.existsSync(`question-bank/media/${f}`)) problems.push(`${tag}: missing ${f}`);
    for (const t of [q.stem, q.sol, q.para || "", q.dr, ...(q.opts || [])]) {
      if (t.replace(/\$\$/g, "").split("$").length % 2 === 0) problems.push(`${tag}: odd $ in ${t.slice(0, 50)}`);
      if ((t.match(/\{/g) || []).length !== (t.match(/\}/g) || []).length) problems.push(`${tag}: braces in ${t.slice(0, 50)}`);
      if (/\\left(?![(\[|.\\])/.test(t)) problems.push(`${tag}: odd \\left in ${t.slice(0, 50)}`);
    }
    const lr = (s) => [(s.match(/\\left/g) || []).length, (s.match(/\\right/g) || []).length];
    for (const t of [q.stem, q.sol, ...(q.opts || [])]) { const [a, b] = lr(t); if (a !== b) problems.push(`${tag}: \\left/\\right mismatch`); }
  }
}
console.log(count, "questions");
console.log(problems.join("\n") || "no problems");
