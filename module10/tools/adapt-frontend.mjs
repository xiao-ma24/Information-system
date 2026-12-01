import { createHash } from 'node:crypto';
import { readFileSync, writeFileSync } from 'node:fs';

const [input, output] = process.argv.slice(2);
if (!input || !output) {
  throw new Error('Usage: node adapt-frontend.mjs <original M10 JavaScript> <output JavaScript>');
}

const file = readFileSync(input);
const expected = '93b02d6bb06dc2f1968326eed5253994af3f7af5e5c0a1f5cbed76851834f2c3';
if (createHash('sha256').update(file).digest('hex') !== expected) {
  throw new Error('The M10 bundle version differs. Review the adapter against that release first.');
}

let source = file.toString('utf8');
const replacements = [
  // Hydrate the six lists before Vue can render its embedded standalone fixture.
  ['A=Ue(null)', 'A=Ue(globalThis.__M10_PORTAL__?.hydrate({projects:Ve,achievements:We,arrivals:kt,expenses:St,processRecords:Ct,closeoutSubmissions:b})??null)'],
  ['function te(){A.value=null', 'function te(){if(globalThis.__M10_PORTAL__){window.clearTimeout(ta);return fp().finally(()=>globalThis.__M10_PORTAL__.logout())}A.value=null'],
  ['async function pp(){try', 'async function pp(){if(globalThis.__M10_PORTAL__){Nn.value=!0;return}try'],
  ['await fetch("/api/bootstrap",{method:"POST"', 'await (globalThis.__M10_PORTAL__?.save??fetch)("/api/bootstrap",{method:"POST"'],
  ['window.addEventListener("keydown",jr),sa(),pp()', 'window.addEventListener("keydown",jr),globalThis.__M10_PORTAL__&&(Xd(),bo(),Eo(),dn()),sa(),pp()'],
  // A scoped view cannot derive a school-wide next number from its row count.
  ['function ac(n){', 'function ac(n){if(globalThis.__M10_PORTAL__)return String(new Date().getFullYear())+n+globalThis.__M10_PORTAL__.randomDigits(6);'],
  ['function Co(n){', 'function Co(n){if(globalThis.__M10_PORTAL__)return String(new Date().getFullYear())+n+globalThis.__M10_PORTAL__.randomDigits(8);'],
  ['l(St.length+1,10)', '(globalThis.__M10_PORTAL__?.randomDigits(10)??l(St.length+1,10))'],
  ['b.find(Y=>Y.projectId===n.id&&Y.status==="pending")', 'b.find(Y=>Y.projectId===n.id&&(Y.status==="pending"||globalThis.__M10_PORTAL__&&Y.status==="returned"))'],
];

for (const [original, replacement] of replacements) {
  const index = source.indexOf(original);
  if (index < 0 || source.indexOf(original, index + original.length) >= 0) {
    throw new Error('Expected one M10 adapter anchor: ' + original);
  }
  source = source.slice(0, index) + replacement + source.slice(index + original.length);
}

writeFileSync(output, source);
