import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';
import { findServerAddresses } from './server-address.mjs';

const fixedAddresses = [
  ["fetch('https://chat.example.org/api/v1')", 'https://chat.example.org'],
  ["new WebSocket('wss://chat.example.org/ws')", 'wss://chat.example.org'],
  ['const api="http://localhost:8080/api/v1"', 'http://localhost:8080'],
  ["const api='//chat.example.org/api/v1'", '//chat.example.org'],
  ["const api='//puffin-server/api/v1'", '//puffin-server'],
  ['const api=`//puffin-server:8080/api/v1`', '//puffin-server'],
  ['<script src="//cdn.example.org/app.js"></script>', '//cdn.example.org'],
  ['@font-face{src:url(//cdn.example.org/font.woff2)}', '//cdn.example.org'],
  ["const server='chat.example.org:8443'", 'chat.example.org:8443'],
  ['{"server": "chat.example.org:8443"}', 'chat.example.org:8443'],
  ["const server='10.1.2.3:8080'", '10.1.2.3:8080'],
  ['const server=`[2001:db8::1]:8443`', '[2001:db8::1]:8443'],
  ['const server="127.0.0.1"', '127.0.0.1'],
  ["const server='[::1]'", '[::1]'],
  ['connecting to localhost', 'localhost'],
];

const noAddresses = [
  "const api='/api/v1'",
  "e.createElementNS('http://www.w3.org/2000/svg','svg')",
  '/*! @license Angular v22.3.0 (c) 2010-2026 Google LLC. https://angular.dev/license */',
  'n=e?t.length:0',
  'return e.startsWith("//")?r:o',
  'a.mat-row:hover{color:red}',
  '//# sourceMappingURL=main.js.map',
  "const page='file:///puffin/index.html'",
  'const path="docs//guide"',
  '<!DOCTYPE html PUBLIC "-//W3C//DTD XHTML 1.0 Strict//EN" "http://www.w3.org/TR/xhtml1/DTD/xhtml1-strict.dtd">',
  "const version='22.3.0'",
  "const time='12:30'",
  'throw new Error("NG0100: value changed after it was checked")',
];

describe('findServerAddresses', () => {
  for (const [code, address] of fixedAddresses) {
    it(`finds ${address} in ${code}`, () => {
      assert.ok(
        findServerAddresses(code).some((finding) => finding.includes(address)),
        `${address} not found, got ${JSON.stringify(findServerAddresses(code))}`,
      );
    });
  }

  for (const code of noAddresses) {
    it(`finds nothing in ${code}`, () => {
      assert.deepEqual(findServerAddresses(code), []);
    });
  }
});

describe('check-no-server-address', () => {
  const script = fileURLToPath(new URL('./check-no-server-address.mjs', import.meta.url));

  function checkBuild(mainJs) {
    const buildDir = mkdtempSync(join(tmpdir(), 'webclient-build-'));
    try {
      writeFileSync(join(buildDir, 'main.js'), mainJs);
      return spawnSync(process.execPath, [script, buildDir], { encoding: 'utf8' });
    } finally {
      rmSync(buildDir, { recursive: true, force: true });
    }
  }

  it('fails a build with a fixed server address', () => {
    const result = checkBuild("const server='chat.example.org:8443';");
    assert.equal(result.status, 1);
    assert.match(result.stderr, /main\.js: chat\.example\.org:8443/);
  });

  it('passes a build without a fixed server address', () => {
    const result = checkBuild("const api='/api/v1';");
    assert.equal(result.status, 0, result.stderr);
  });
});
