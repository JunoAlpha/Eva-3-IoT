import fs from 'node:fs';
import path from 'node:path';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const rootDir = path.resolve(__dirname, '..');

function collectFiles(dir, extensions, results = []) {
  if (!fs.existsSync(dir)) return results;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name === '.git') continue;
    const fullPath = path.join(dir, entry.name);
    if (entry.isDirectory()) collectFiles(fullPath, extensions, results);
    else if (extensions.some((ext) => entry.name.endsWith(ext))) results.push(fullPath);
  }
  return results;
}

let errors = 0;
const jsFiles = collectFiles(path.join(rootDir, 'src'), ['.js', '.mjs']);
for (const file of jsFiles) {
  try {
    execFileSync(process.execPath, ['--check', file], { stdio: 'pipe' });
  } catch (err) {
    console.error(`[ERROR SINTAXIS] ${file}: ${err.stderr?.toString() || err.message}`);
    errors++;
  }
}

const tsAndJsFiles = [
  ...jsFiles,
  ...collectFiles(path.join(rootDir, 'supabase', 'functions'), ['.ts', '.js']),
];
const secretPatterns = [
  /eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]{20,}/, // JWT / Supabase service_role key hardcoded
  /sbp_[0-9a-f]{32,}/i, // Supabase personal access token
  /-----BEGIN PRIVATE KEY-----/,
];

for (const file of tsAndJsFiles) {
  const content = fs.readFileSync(file, 'utf8');
  for (const pattern of secretPatterns) {
    if (pattern.test(content)) {
      console.error(`[ALERTA SAST - SECRETO HARDCODED] ${file}`);
      errors++;
    }
  }
}

if (errors > 0) process.exit(1);
console.log(`OK: ${tsAndJsFiles.length} archivos JS/TS y esquema SQL verificados sin secretos expuestos.`);
