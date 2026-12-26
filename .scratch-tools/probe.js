const fs = require('fs');
const buf = fs.readFileSync(process.argv[2]);
console.log('bytes', buf.length, 'pages', (buf.toString('latin1').match(/\/Type\s*\/Page[^s]/g) || []).length);
