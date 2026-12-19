// Tests of the web client image. They build the image from the output of `npm run build` and start containers with
// the Docker CLI, so they need a running Docker daemon. Run them with `npm run test:image`.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { existsSync, readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { setTimeout as sleep } from 'node:timers/promises';
import { after, before, describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

const webclientDir = fileURLToPath(new URL('..', import.meta.url));
const buildDir = join(webclientDir, 'dist/webclient/browser');
const image = `puffin-webclient:test-${process.pid}`;
const containers = [];

const SERVER_URL = 'https://chat.example.org';
const policy = (connectSrc) =>
  `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; connect-src ${connectSrc}; ` +
  `object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'`;

function docker(...args) {
  const result = spawnSync('docker', args, { encoding: 'utf8' });
  if (result.error) {
    throw result.error;
  }
  return result;
}

function dockerOk(...args) {
  const result = docker(...args);
  assert.equal(result.status, 0, `docker ${args.join(' ')} failed:\n${result.stderr}`);
  return result.stdout.trim();
}

function runContainer(env) {
  const envArgs = Object.entries(env).flatMap(([name, value]) => ['--env', `${name}=${value}`]);
  const id = dockerOk('run', '--detach', '--publish', '127.0.0.1::8080', ...envArgs, image);
  containers.push(id);
  return id;
}

function logs(id) {
  const result = docker('logs', id);
  return result.stdout + result.stderr;
}

/** Starts a container and waits until nginx answers. */
async function startWebClient(env = {}) {
  const id = runContainer(env);
  const port = dockerOk('port', id, '8080/tcp').split('\n')[0].split(':').pop();
  const url = `http://127.0.0.1:${port}`;
  for (let attempt = 0; attempt < 50; attempt++) {
    try {
      await fetch(url);
      return { id, url };
    } catch {
      await sleep(200);
    }
  }
  throw new Error(`The web client did not answer on ${url}:\n${logs(id)}`);
}

/** Starts a container that is expected to stop by itself, and returns its exit code and log. */
async function startAndWaitForExit(env) {
  const id = runContainer(env);
  for (let attempt = 0; attempt < 50; attempt++) {
    const [status, exitCode] = dockerOk(
      'inspect',
      '--format',
      '{{.State.Status}} {{.State.ExitCode}}',
      id,
    ).split(' ');
    if (status === 'exited') {
      return { exitCode: Number(exitCode), log: logs(id) };
    }
    await sleep(200);
  }
  return { exitCode: undefined, log: logs(id) };
}

before(() => {
  assert.ok(
    existsSync(join(buildDir, 'index.html')),
    `${buildDir} has no build. Run npm run build first.`,
  );
  dockerOk('build', '--tag', image, webclientDir);
});

after(() => {
  for (const id of containers) {
    docker('rm', '--force', id);
  }
  docker('image', 'rm', '--force', image);
});

describe('web client image without PUFFIN_SERVER_URL', () => {
  let webClient;
  before(async () => (webClient = await startWebClient()));

  it('tells the web client to call the API on its own address', async () => {
    const response = await fetch(`${webClient.url}/config.json`);

    assert.equal(response.status, 200);
    assert.equal(response.headers.get('content-type'), 'application/json');
    assert.deepEqual(await response.json(), {});
  });

  it('lets the browser connect to its own address only', async () => {
    const response = await fetch(webClient.url);

    assert.equal(response.headers.get('content-security-policy'), policy("'self'"));
  });
});

describe('web client image with PUFFIN_SERVER_URL', () => {
  let webClient;
  before(async () => (webClient = await startWebClient({ PUFFIN_SERVER_URL: `${SERVER_URL}/` })));

  it('tells the web client the server address, without the trailing slash', async () => {
    const response = await fetch(`${webClient.url}/config.json`);

    assert.equal(response.status, 200);
    assert.deepEqual(await response.json(), { serverUrl: SERVER_URL });
  });

  it('lets the browser connect to the server address', async () => {
    const response = await fetch(webClient.url);

    assert.equal(response.headers.get('content-security-policy'), policy(`'self' ${SERVER_URL}`));
  });

  it('names the server address in its log', () => {
    assert.match(
      logs(webClient.id),
      /The web client calls the server at https:\/\/chat\.example\.org\./,
    );
  });

  it('sends the security headers with every response', async () => {
    const script = readdirSync(buildDir).find((file) => /^main-.+\.js$/.test(file));
    for (const path of [
      '/',
      '/index.html',
      '/config.json',
      `/${script}`,
      '/favicon.ico',
      '/chat/42',
      '/api/v1/version',
    ]) {
      const response = await fetch(webClient.url + path);
      const headers = response.headers;

      assert.equal(headers.get('content-security-policy'), policy(`'self' ${SERVER_URL}`), path);
      assert.equal(headers.get('x-content-type-options'), 'nosniff', path);
      assert.equal(headers.get('referrer-policy'), 'no-referrer', path);
      assert.equal(headers.get('server'), 'nginx', `${path}: no nginx version`);
    }
  });

  it('serves an index.html that the policy does not block', async () => {
    const html = await (await fetch(`${webClient.url}/index.html`)).text();

    assert.match(html, /<app-root>/);
    const scripts = html.match(/<script\b[^>]*>/gi) ?? [];
    assert.ok(scripts.length > 0);
    for (const script of scripts) {
      assert.match(script, /\bsrc="[^"]+"/, `inline script: ${script}`);
    }
    assert.doesNotMatch(html, /\son[a-z]+\s*=/i, 'inline event handler');
  });

  it('lets the browser revalidate index.html and config.json every time', async () => {
    for (const path of ['/', '/index.html', '/config.json']) {
      const response = await fetch(webClient.url + path);

      assert.equal(response.headers.get('cache-control'), 'no-cache', path);
    }
  });

  it('answers routes of the web client with index.html', async () => {
    const response = await fetch(`${webClient.url}/chat/42`);

    assert.equal(response.status, 200);
    assert.match(await response.text(), /<app-root>/);
  });

  it('does not answer API requests, which belong to the server', async () => {
    const response = await fetch(`${webClient.url}/api/v1/version`);

    assert.equal(response.status, 404);
  });

  it('runs nginx without root rights', () => {
    assert.equal(dockerOk('inspect', '--format', '{{.Config.User}}', image), '101');
    const processes = dockerOk('exec', webClient.id, 'ps', '-o', 'user,args').split('\n').slice(1);
    assert.ok(processes.some((line) => line.includes('nginx: master process')));
    assert.ok(processes.some((line) => line.includes('nginx: worker process')));
    for (const line of processes) {
      assert.match(line, /^nginx\s/, line);
    }
  });
});

describe('web client image with host names that are not IP addresses', () => {
  const hostNames = {
    'http://localhost:8080': 'http://localhost:8080',
    'https://puffin-2.example.org:8443/': 'https://puffin-2.example.org:8443',
    'http://10.example.org': 'http://10.example.org',
  };

  for (const [address, serverUrl] of Object.entries(hostNames)) {
    it(`writes ${serverUrl} into config.json for ${JSON.stringify(address)}`, async () => {
      const webClient = await startWebClient({ PUFFIN_SERVER_URL: address });

      const response = await fetch(`${webClient.url}/config.json`);

      assert.deepEqual(await response.json(), { serverUrl });
    });
  }
});

describe('web client image with an invalid PUFFIN_SERVER_URL', () => {
  const invalidAddresses = [
    'chat.example.org',
    'ftp://chat.example.org',
    'https://chat.example.org/app',
    'https://chat.example.org?x=1',
    'https://user@chat.example.org',
    'https://chat.example.org:99999',
    'https://*.example.org',
    "https://chat.example.org; script-src 'unsafe-inline'",
    '"https://chat.example.org"',
    'https://chat.example.org\nadd_header X-Test 1;',
    'http://[::1]:8080',
    'http://127.0.0.1:8080',
    'https://192.168.10.20',
    'http://0x7f.1',
  ];

  for (const address of invalidAddresses) {
    it(`stops before nginx starts with ${JSON.stringify(address)}`, async () => {
      const { exitCode, log } = await startAndWaitForExit({ PUFFIN_SERVER_URL: address });

      assert.equal(exitCode, 1, log);
      assert.match(log, /PUFFIN_SERVER_URL is not a server address/);
      assert.doesNotMatch(log, /start worker process/);
    });
  }
});
