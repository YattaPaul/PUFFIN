// Fails when the web client build contains a fixed server address (E-33).
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';
import { findServerAddresses } from './server-address.mjs';

const buildDir = process.argv[2] ?? 'dist/webclient/browser';

const files = readdirSync(buildDir, { recursive: true, withFileTypes: true })
  .filter((entry) => entry.isFile() && /\.(html|js|mjs|css|json|webmanifest)$/.test(entry.name))
  .map((entry) => join(entry.parentPath, entry.name));

const findings = files.flatMap((file) =>
  findServerAddresses(readFileSync(file, 'utf8')).map((address) => `${file}: ${address}`),
);

if (findings.length > 0) {
  console.error('Fixed server addresses found in the web client build:');
  findings.forEach((finding) => console.error(`  ${finding}`));
  process.exit(1);
}
console.log(`No fixed server address in ${files.length} files of ${buildDir}.`);
