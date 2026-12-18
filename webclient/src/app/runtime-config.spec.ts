import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { VersionService } from '../generated/api';
import {
  API_PATH,
  apiBasePath,
  loadRuntimeConfig,
  parseRuntimeConfig,
  RUNTIME_CONFIG_FILE,
} from './runtime-config';

describe('parseRuntimeConfig', () => {
  it('takes the server address', () => {
    expect(parseRuntimeConfig({ serverUrl: 'https://chat.example.org' })).toEqual({
      serverUrl: 'https://chat.example.org',
    });
  });

  it('writes the server address as an origin', () => {
    expect(parseRuntimeConfig({ serverUrl: 'HTTPS://Chat.Example.org:443/' })).toEqual({
      serverUrl: 'https://chat.example.org',
    });
    expect(parseRuntimeConfig({ serverUrl: 'http://localhost:8080' })).toEqual({
      serverUrl: 'http://localhost:8080',
    });
  });

  it('has no server address when the file names none', () => {
    expect(parseRuntimeConfig({})).toEqual({});
  });

  it.each([null, [], 'https://chat.example.org', 42])(
    'refuses %j as content of the file',
    (content) => {
      expect(() => parseRuntimeConfig(content)).toThrow(
        `${RUNTIME_CONFIG_FILE} must hold a JSON object`,
      );
    },
  );

  it.each([
    '',
    42,
    null,
    'chat.example.org',
    'ftp://chat.example.org',
    'javascript:alert(1)',
    'https://chat.example.org/app',
    'https://chat.example.org/?x=1',
    'https://chat.example.org/#chat',
    'https://user:secret@chat.example.org',
  ])('refuses %j as server address', (serverUrl) => {
    expect(() => parseRuntimeConfig({ serverUrl })).toThrow(
      `serverUrl in ${RUNTIME_CONFIG_FILE} is no server address`,
    );
  });
});

describe('loadRuntimeConfig', () => {
  it('reads the file next to index.html, bypassing the browser cache', async () => {
    const fetchFile = vi
      .fn<typeof fetch>()
      .mockResolvedValue(Response.json({ serverUrl: 'https://chat.example.org' }));

    await expect(loadRuntimeConfig(fetchFile)).resolves.toEqual({
      serverUrl: 'https://chat.example.org',
    });
    expect(fetchFile).toHaveBeenCalledWith('config.json', { cache: 'no-store' });
  });

  it('fails when the file cannot be loaded', async () => {
    const fetchFile = vi.fn<typeof fetch>().mockResolvedValue(new Response('', { status: 404 }));

    await expect(loadRuntimeConfig(fetchFile)).rejects.toThrow(
      'Cannot load config.json: HTTP status 404',
    );
  });

  it('fails when the file is no JSON', async () => {
    const fetchFile = vi
      .fn<typeof fetch>()
      .mockResolvedValue(new Response('<!doctype html>', { status: 200 }));

    await expect(loadRuntimeConfig(fetchFile)).rejects.toThrow(SyntaxError);
  });

  it('fails when the file names an invalid server address', async () => {
    const fetchFile = vi
      .fn<typeof fetch>()
      .mockResolvedValue(Response.json({ serverUrl: 'chat.example.org' }));

    await expect(loadRuntimeConfig(fetchFile)).rejects.toThrow('is no server address');
  });
});

describe('apiBasePath', () => {
  it('puts the API path after the server address', () => {
    expect(apiBasePath({ serverUrl: 'https://chat.example.org' })).toBe(
      'https://chat.example.org/api/v1',
    );
  });

  it('is the API path on the own address without a server address', () => {
    expect(apiBasePath({})).toBe('/api/v1');
  });

  it('is the path the API client was generated with', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });

    expect(TestBed.inject(VersionService).configuration.basePath).toBe(API_PATH);
  });
});
