import * as mupdf from "mupdf";
import fs from "fs";
const [,, pdf, out] = process.argv;
fs.mkdirSync(out, { recursive: true });
const doc = mupdf.Document.openDocument(fs.readFileSync(pdf), "application/pdf");
let txt = "";
for (let i = 0; i < doc.countPages(); i++) {
  const p = doc.loadPage(i);
  txt += `\n=== PAGE ${i + 1} ===\n` + p.toStructuredText("preserve-whitespace").asText();
  if (process.argv[4]) {
    const pix = p.toPixmap(mupdf.Matrix.scale(1.4, 1.4), mupdf.ColorSpace.DeviceRGB, false);
    fs.writeFileSync(`${out}/p${String(i + 1).padStart(2, "0")}.png`, pix.asPNG());
  }
}
fs.writeFileSync(out + "/text.txt", txt);
console.log("pages", doc.countPages(), "chars", txt.length);
