const fs = require('fs');
const path = require('path');
const babel = require('@babel/core');
const presetEnv = require('@babel/preset-env');

const htmlPath = path.join('app', 'src', 'main', 'assets', 'wimbrooke.html');
const html = fs.readFileSync(htmlPath, 'utf8');
let transformed = 0;

function transpile(source, filename) {
  const result = babel.transformSync(source, {
    filename,
    configFile: false,
    babelrc: false,
    sourceType: 'script',
    comments: true,
    compact: false,
    presets: [[presetEnv, {
      targets: { chrome: '66' },
      bugfixes: true,
      modules: false
    }]]
  });
  return result.code;
}

// Convert inline application scripts for the Android 9 / Chromium 66 WebView.
// External XLSX and jsPDF distributions are already published with legacy-browser support.
const output = html.replace(/(<script\\b[^>]*>)([\\s\\S]*?)(<\\/script\\s*>)/gi, (whole, open, body, close) => {
  if (!body.trim() || /\\bsrc\\s*=|\\btype\\s*=\\s*["']application\\/(?:json|ld\\+json)["']/i.test(open)) return whole;
  transformed++;
  return open + transpile(body, htmlPath + ':inline') + close;
});
fs.writeFileSync(htmlPath, output, 'utf8');

// Tailwind's CDN build is generated at build time and may use syntax newer than WebView 66.
const tailwindPath = path.join('app', 'src', 'main', 'assets', 'vendor', 'tailwind.js');
if (fs.existsSync(tailwindPath)) {
  const source = fs.readFileSync(tailwindPath, 'utf8');
  fs.writeFileSync(tailwindPath, transpile(source, tailwindPath), 'utf8');
}
console.log('WebView 66 compatibility: transpiled ' + transformed + ' inline application scripts and Tailwind.');
