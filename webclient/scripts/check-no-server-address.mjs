// Fails when the web client build contains a fixed server address.
// The server address is configured at runtime, never at build time (E-33).
import { readdirSync, readFileSync } from 'node:fs';
import { join } from 'node:path';

const buildDir = process.argv[2] ?? 'dist/webclient/browser';

// Hosts that appear in every Angular bundle but are no servers: XML namespaces and license notices.
const allowedHosts = new Set(['www.w3.org', 'www.apache.org', 'angular.dev']);

const absoluteUrl = /\b(?:https?|wss?):\/\/([^/\s"'`)<>]+)/g;
const loopbackHost = /\blocalhost\b|\b127\.0\.0\.1\b|\b0\.0\.0\.0\b|\[::1\]/g;

const files = readdirSync(buildDir, { recursive: true, withFileTypes: true })
  .filter((entry) => entry.isFile() && /\.(html|js|mjs|css|json|webmanifest)$/.test(entry.name))
  .map((entry) => join(entry.parentPath, entry.name));

const findings = files.flatMap((file) => {
  const content = readFileSync(file, 'utf8');
  const urls = [...content.matchAll(absoluteUrl)]
    .filter((match) => !allowedHosts.has(match[1]))
    .map((match) => match[0]);
  const loopbacks = [...content.matchAll(loopbackHost)].map((match) => match[0]);
  return [...urls, ...loopbacks].map((address) => `${file}: ${address}`);
});

if (findings.length > 0) {
  console.error('Fixed server addresses found in the web client build:');
  findings.forEach((finding) => console.error(`  ${finding}`));
  process.exit(1);
}
console.log(`No fixed server address in ${files.length} files of ${buildDir}.`);
