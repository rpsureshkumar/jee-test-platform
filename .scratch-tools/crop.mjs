// Usage: node crop.mjs <pdf> <outdir-root> ; crop list below in 1.4x-preview pixel coordinates.
import * as mupdf from "mupdf";
import fs from "fs";
const [,, pdf, root] = process.argv;
const doc = mupdf.Document.openDocument(fs.readFileSync(pdf), "application/pdf");
const crops = [
  ["adv-2026-p2-phy-05", "prisms.png", 13, 296, 172, 614, 428],
  ["adv-2026-p2-phy-12", "layers.png", 17, 316, 170, 582, 389],
  ["adv-2026-p2-che-03", "options.png", 22, 130, 150, 765, 370],
  ["adv-2026-p2-che-04", "galactose.png", 23, 132, 128, 350, 256],
  ["adv-2026-p2-che-04", "options.png", 23, 130, 307, 765, 856],
  ["adv-2026-p2-che-05", "options.png", 25, 130, 150, 765, 564],
  ["adv-2026-p2-che-08", "scheme.png", 26, 130, 330, 765, 572],
  ["adv-2026-p2-che-17", "scheme.png", 30, 86, 168, 742, 472],
];
const S = 2, K = S / 1.4;
for (const [id, name, pg, x0, y0, x1, y1] of crops) {
  const page = doc.loadPage(pg - 1);
  const bbox = [Math.round(x0 * K), Math.round(y0 * K), Math.round(x1 * K), Math.round(y1 * K)];
  const pix = new mupdf.Pixmap(mupdf.ColorSpace.DeviceRGB, bbox, false);
  pix.clear(255);
  const dev = new mupdf.DrawDevice(mupdf.Matrix.scale(S, S), pix);
  page.run(dev, mupdf.Matrix.identity);
  dev.close();
  fs.mkdirSync(`${root}/${id}`, { recursive: true });
  fs.writeFileSync(`${root}/${id}/${name}`, pix.asPNG());
  console.log(id, name, bbox.join(","));
}
