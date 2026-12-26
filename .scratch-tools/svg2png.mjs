import * as mupdf from "mupdf";
import fs from "fs";
const [,, out, ...files] = process.argv;
for (const f of files) {
  let doc;
  try { doc = mupdf.Document.openDocument(fs.readFileSync(f), "svg"); }
  catch (e) { console.log(f, String(e.message || e).slice(0, 200)); continue; }
  const pix = doc.loadPage(0).toPixmap(mupdf.Matrix.scale(1.5, 1.5), mupdf.ColorSpace.DeviceRGB, false);
  const name = f.split("/").slice(-2).join("_").replace(".svg", ".png");
  fs.writeFileSync(`${out}/${name}`, pix.asPNG());
  console.log(name);
}
