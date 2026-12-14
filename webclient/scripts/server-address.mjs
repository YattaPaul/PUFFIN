// Finds fixed server addresses in web client build output.
// The server address is configured at runtime, never at build time (E-33).

// Hosts that appear in every Angular bundle but are no servers: XML namespaces and license notices.
const allowedHosts = new Set(['www.w3.org', 'www.apache.org', 'angular.dev']);

const label = '[a-z0-9](?:[a-z0-9-]*[a-z0-9])?';
const domainName = `(?:${label}\\.)+[a-z][a-z0-9-]*`;
const ipv4 = '\\d{1,3}(?:\\.\\d{1,3}){3}';
const ipv6 = '\\[[0-9a-f.]*:[0-9a-f:.]*\\]';
const host = `(?:${domainName}|${ipv4}|${ipv6}|localhost)`;

const addressPatterns = [
  // https://host, http://host, wss://host, ws://host
  /\b(?:https?|wss?):\/\/([^/\s"'`)<>]+)/gi,
  // //host, without a scheme. Here also a hostname without a dot, such as a Docker Compose service name,
  // but not the owner in a public identifier like "-//W3C//DTD XHTML 1.0 Strict//EN".
  new RegExp(`(?<![\\w:/\\\\+-])//(${host}|${label})(?![\\w.-])`, 'gi'),
  // host:port and IP:port at the start of a string or word. Minified code has expressions like
  // `a?b.length:0` that look the same, but never directly after a quote, a bracket or a space.
  new RegExp(`(?<=^|[\\s"'\`(=])(${host}):\\d{1,5}(?![\\w.])`, 'gim'),
  // Loopback addresses anywhere
  /(?<!\w)(localhost|127\.0\.0\.1|0\.0\.0\.0|\[::1\])(?!\w)/gi,
];

export function findServerAddresses(content) {
  const addresses = addressPatterns.flatMap((pattern) =>
    [...content.matchAll(pattern)]
      .filter((match) => !allowedHosts.has(match[1].toLowerCase()))
      .map((match) => match[0]),
  );
  return [...new Set(addresses)];
}
