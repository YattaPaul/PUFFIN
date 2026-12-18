import { EnvironmentProviders } from '@angular/core';
import { provideApi } from '../generated/api';

/**
 * Settings the web client reads when it starts, from `config.json` next to its `index.html`. The container image
 * writes this file from its environment when it starts, so one build fits every installation (AW-11, E-33).
 */
export interface RuntimeConfig {
  /**
   * Address of the Puffin server, such as `https://chat.example.org`. Without it, the web client calls the API on
   * its own address.
   */
  readonly serverUrl?: string;
}

export const RUNTIME_CONFIG_FILE = 'config.json';

/** Path of the API on the server, the `servers` entry of the API specification. */
export const API_PATH = '/api/v1';

export async function loadRuntimeConfig(fetchFile: typeof fetch = fetch): Promise<RuntimeConfig> {
  // Not from the browser cache: a restart of the container with another address must take effect.
  const response = await fetchFile(RUNTIME_CONFIG_FILE, { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Cannot load ${RUNTIME_CONFIG_FILE}: HTTP status ${response.status}`);
  }
  return parseRuntimeConfig(await response.json());
}

export function parseRuntimeConfig(content: unknown): RuntimeConfig {
  if (typeof content !== 'object' || content === null || Array.isArray(content)) {
    throw new Error(`${RUNTIME_CONFIG_FILE} must hold a JSON object`);
  }
  const { serverUrl } = content as { serverUrl?: unknown };
  if (serverUrl === undefined) {
    return {};
  }
  const origin = typeof serverUrl === 'string' ? originOf(serverUrl) : undefined;
  if (origin === undefined) {
    // No example address in the message: the build must not contain one (scripts/check-no-server-address.mjs).
    throw new Error(
      `serverUrl in ${RUNTIME_CONFIG_FILE} is no server address of scheme, host and port: ${JSON.stringify(serverUrl)}`,
    );
  }
  return { serverUrl: origin };
}

export function apiBasePath(config: RuntimeConfig): string {
  return (config.serverUrl ?? '') + API_PATH;
}

/** Lets the API client generated from the specification call the server that `config` names. */
export function provideServerAddress(config: RuntimeConfig): EnvironmentProviders {
  return provideApi(apiBasePath(config));
}

function originOf(address: string): string | undefined {
  let url: URL;
  try {
    url = new URL(address);
  } catch {
    return undefined;
  }
  const onlyOrigin =
    (url.protocol === 'https:' || url.protocol === 'http:') &&
    url.username === '' &&
    url.password === '' &&
    url.pathname === '/' &&
    !address.includes('?') &&
    !address.includes('#');
  return onlyOrigin ? url.origin : undefined;
}
