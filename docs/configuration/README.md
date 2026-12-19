# Configuration reference

This page lists every setting an operator can change, per component. Each component is built once, and the same artifact runs in every environment; what differs between environments comes from configuration only, never from the build (AW-11).

## How settings are passed

The server is a Spring Boot application and reads its settings from environment variables. Spring Boot reads more of its own properties the same way; this page lists only the ones Puffin uses.

The web client runs in its own container. Its settings are environment variables of that container, read each time the container starts. The image stays the same (E-33).

Passwords and other secrets are passed as environment variables too. They never go into the repository or a log.

## Server

| Variable                      | Default | Effect                                                                                                                                                                                                                | Since |
| ----------------------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----- |
| `SPRING_DATASOURCE_URL`       | none    | JDBC URL of the PostgreSQL database, for example `jdbc:postgresql://localhost:5432/puffin`. Required.                                                                                                                 | 0.1.0 |
| `SPRING_DATASOURCE_USERNAME`  | none    | Database user.                                                                                                                                                                                                        | 0.1.0 |
| `SPRING_DATASOURCE_PASSWORD`  | none    | Password of the database user.                                                                                                                                                                                        | 0.1.0 |
| `SERVER_PORT`                 | `8080`  | HTTP port of the server.                                                                                                                                                                                              | 0.1.0 |
| `PUFFIN_CORS_ALLOWED_ORIGINS` | none    | Addresses of web clients on another origin that may call the API, comma-separated, for example `https://chat.example.org,http://localhost:8081`. See [Web client on another address](#web-client-on-another-address). | 0.1.0 |

Without `SPRING_DATASOURCE_URL`, the server does not start and reports: `Failed to configure a DataSource: 'url' attribute is not specified and no embedded datasource could be configured.`

PostgreSQL 16 to 18 is supported (E-64). On startup, the server brings the database schema up to date, see [Database migrations](../data-model/#migrations).

### Web client on another address

A browser lets a web client call an API on another origin, that is another scheme, host or port, only if the server allows it (CORS). If the web client and the API share one address, for example behind a reverse proxy that puts both under one domain, as recommended (E-33), leave `PUFFIN_CORS_ALLOWED_ORIGINS` unset. Behind a reverse proxy that terminates TLS, the server needs the setting for a trusted proxy, which is planned; without it, the server rejects requests that carry an `Origin` header of its own domain, which browsers send with every method except GET and HEAD.

- Each entry is an address of scheme `http` or `https`, a host and, if needed, a port, as the browser shows it in its address bar, without path. Letter case, a trailing `/` and the default port (`:443` for `https`, `:80` for `http`) do not matter.
- The server compares the addresses exactly: `https://chat.example.org` allows neither `https://www.chat.example.org` nor `http://chat.example.org`. There is no wildcard. List only web clients you trust: an allowed address may send the browser's credentials along, such as a session cookie.
- The server rejects a cross-origin request to the API from any other address with status 403 and the body `Invalid CORS request`, before the API handles it. Without allowed addresses, it rejects every cross-origin request to the API. Requests without an `Origin` header, such as those from `curl`, are not affected.
- With an invalid entry, the server does not start and names it, for example: `'https://*.example.org' is not a web client address. List each address with scheme and host and, if needed, port, such as https://chat.example.org or http://localhost:8081, without path and without wildcard.`

## Web client

The web client is delivered as a container image with nginx (E-35). The container serves it on port 8080 and runs as an unprivileged user (UID 101), not as root.

| Variable            | Default | Effect                                                                                                                                                                                                                                  | Since |
| ------------------- | ------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ----- |
| `PUFFIN_SERVER_URL` | none    | Address of the Puffin server that the web client calls: scheme, host name and, if needed, port, without path, for example `https://api.chat.example.org`. Without it, the web client calls the API on its own address, under `/api/v1`. | 0.1.0 |

When the container starts, it writes the address into `config.json`, which the web client reads when it loads in the browser, and into the Content-Security-Policy, which allows the browser to connect to that address. Another address only takes a restart of the container with another value, not a new image. The container's log names the address in use, for example `The web client calls the server at https://api.chat.example.org.`

- **Without `PUFFIN_SERVER_URL`**, the web client calls `/api/v1` on its own address. A reverse proxy in front of it then has to forward `/api/` to the server; the web client's container answers `/api/` itself with status 404. Setting up the reverse proxy will be described in the installation guide, which is planned.
- **With `PUFFIN_SERVER_URL`**, the address is the one the browser uses to reach the server, not one within a Docker network: the web client runs in the browser. The server has to allow the web client's address in `PUFFIN_CORS_ALLOWED_ORIGINS`, see [Web client on another address](#web-client-on-another-address).
- **An invalid value** stops the container before nginx starts, with `PUFFIN_SERVER_URL is not a server address: '…'` in its log. A path, a query, quotes, spaces or several addresses are invalid, and so is an IP address such as `http://192.168.1.10:8080` or `http://[::1]:8080`: by the Content-Security-Policy standard, a source never matches an IP address, so a browser that follows it could not call the server. Use a host name, for a test on your own machine `localhost`.

### Security headers

Every response of the web client's container carries these headers:

| Header                    | Value                                                                                                                                                                                             |
| ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| `Content-Security-Policy` | `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; connect-src 'self' <PUFFIN_SERVER_URL>; object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none'` |
| `X-Content-Type-Options`  | `nosniff`                                                                                                                                                                                         |
| `Referrer-Policy`         | `no-referrer`                                                                                                                                                                                     |

Without `PUFFIN_SERVER_URL`, `connect-src` is `'self'` only. Scripts load only from the web client's own address, and inline scripts are not allowed. Inline styles are allowed, because Angular adds the styles of its components as `<style>` elements at runtime. `frame-ancestors 'none'` keeps other pages from embedding the web client in a frame. `index.html` and `config.json` are sent with `Cache-Control: no-cache`, so that browsers load a new version or a new address after an update or a restart. nginx does not name its version.

### Run the image

The images are not published yet; the release that publishes them to a container registry is planned. Until then, build the image from the repository. This needs Node.js, Java and Docker, see [Environment](../developer-guide/environment.md):

```bash
cd webclient
npm ci
npm run build
docker build --tag puffin-webclient:dev .
cd ..
```

The example runs the web client on <http://localhost:8081> and the server on <http://localhost:8080> on the same machine. These are two origins, so the server has to allow the web client's address.

1. Start the server as described in [Run the server locally](../developer-guide/build.md#run-the-server-locally), with the web client's address allowed. Set `PUFFIN_CORS_ALLOWED_ORIGINS` in addition to the database connection described there:

   ```bash
   export PUFFIN_CORS_ALLOWED_ORIGINS=http://localhost:8081
   java -jar server/target/puffin-server-0.1.0-SNAPSHOT.jar
   ```

2. Start the web client in a second terminal:

   ```bash
   docker run --detach --name puffin-webclient --publish 8081:8080 --env PUFFIN_SERVER_URL=http://localhost:8080 puffin-webclient:dev
   ```

3. Check that it runs:

   - `docker logs puffin-webclient` shows `The web client calls the server at http://localhost:8080.`
   - `curl http://localhost:8081/config.json` answers with `{"serverUrl":"http://localhost:8080"}`
   - `curl -I http://localhost:8081/` shows the security headers above, with `connect-src 'self' http://localhost:8080`
   - <http://localhost:8081/> shows the web client's start page, Puffin
   - The server accepts the web client's address: `curl -i -H 'Origin: http://localhost:8081' http://localhost:8080/api/v1/version` answers with status 200 and `Access-Control-Allow-Origin: http://localhost:8081`
   - The server rejects any other address: `curl -i -H 'Origin: http://localhost:8082' http://localhost:8080/api/v1/version` answers with status 403 and `Invalid CORS request`

   The web client does not call the API yet; checking the server version when it starts is planned. To see that the browser may call the server from the web client, open the browser's developer tools on <http://localhost:8081/> and run in the console:

   ```js
   await (await fetch("http://localhost:8080/api/v1/version", { credentials: "include" })).json();
   ```

   It shows the server's versions. A web client on an address that the server does not allow gets a CORS error in the console instead.

4. To use another server address, remove the container and start it again with the new value. To stop the web client:

   ```bash
   docker rm --force puffin-webclient
   ```

## Adding a setting

A change that adds or changes a setting updates this page in the same pull request (E-52). Use one row per variable:

| Column   | Content                                                                                                                       |
| -------- | ----------------------------------------------------------------------------------------------------------------------------- |
| Variable | Name of the environment variable, in code format                                                                              |
| Default  | Value used when the variable is not set, or "none"                                                                            |
| Effect   | What the setting changes, with an example if the format is not obvious. "Required" if the component does not start without it |
| Since    | Version of the component that introduced the variable, for example `0.2.0`                                                    |

Versions are those of the component: the server package and the web client each have their own (AW-2). The first release of each will be 0.1.0; neither has been released yet.
