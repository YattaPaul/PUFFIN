package io.github.yattapaul.puffin.server.web;

import static java.util.function.Predicate.not;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Addresses of the web clients that may call the API from another origin (E-33). Set with the environment variable
 * {@code PUFFIN_CORS_ALLOWED_ORIGINS}, as a comma-separated list.
 *
 * @param allowedOrigins each address as a browser sends it in the {@code Origin} header: scheme, host and, unless it
 *                       is the scheme's default port, the port. Empty if the web client runs under the server's own
 *                       address.
 */
@ConfigurationProperties("puffin.cors")
record CorsProperties(List<String> allowedOrigins) {

    CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of()
                : allowedOrigins.stream().filter(not(String::isBlank)).map(CorsProperties::origin).distinct().toList();
    }

    /**
     * Normalizes an address to the form browsers send. Anything that is not exactly one origin is refused, above all
     * a wildcard, because the API answers cross-origin requests with credentials allowed.
     */
    static String origin(String address) {
        URI uri;
        try {
            uri = new URI(address.strip());
        } catch (URISyntaxException e) {
            throw notAnOrigin(address);
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        int defaultPort = switch (scheme) {
            case "http" -> 80;
            case "https" -> 443;
            default -> throw notAnOrigin(address);
        };
        int port = uri.getPort();
        boolean onlyOrigin = uri.getHost() != null && uri.getRawUserInfo() == null && uri.getRawQuery() == null
                && uri.getRawFragment() == null && (uri.getRawPath().isEmpty() || uri.getRawPath().equals("/"));
        if (!onlyOrigin || port == 0 || port > 65535) {
            throw notAnOrigin(address);
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        return scheme + "://" + host + (port == -1 || port == defaultPort ? "" : ":" + port);
    }

    private static IllegalArgumentException notAnOrigin(String address) {
        return new IllegalArgumentException("'" + address + "' is not a web client address. List each address with"
                + " scheme and host and, if needed, port, such as https://chat.example.org or http://localhost:8081,"
                + " without path and without wildcard.");
    }
}
