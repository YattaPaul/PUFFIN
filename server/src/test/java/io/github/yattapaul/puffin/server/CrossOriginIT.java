package io.github.yattapaul.puffin.server;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Cross-origin requests to the running server, with {@value #ALLOWED} as the allowed web client address (E-33).
 * The address is set as the property behind {@code PUFFIN_CORS_ALLOWED_ORIGINS}; that the environment variable
 * sets it is checked by {@code CorsPropertiesTest}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
        properties = "puffin.cors.allowed-origins=" + CrossOriginIT.ALLOWED)
@Testcontainers
class CrossOriginIT {

    static final String ALLOWED = "https://chat.example.org";

    private static final String VERSION_PATH = "/api/v1/version";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            "postgres:" + System.getProperty("puffin.it.postgres.version", "18") + "-alpine");

    @LocalServerPort
    private int port;

    @Test
    void webClientUnderTheAllowedAddressGetsTheVersion() {
        var response = getVersion(ALLOWED);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo(ALLOWED);
        assertThat(response.getHeaders().getAccessControlAllowCredentials()).isTrue();
        assertThat(response.getBody()).contains("\"serverVersion\"");
    }

    @Test
    void webClientUnderAnotherAddressIsRejected() {
        var response = getVersion("https://other.example.org");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isNull();
        assertThat(response.getBody()).isEqualTo("Invalid CORS request");
    }

    @Test
    void preflightIsAnsweredOnlyForTheAllowedAddress() {
        assertThat(preflight(ALLOWED).getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(preflight(ALLOWED).getHeaders().getAccessControlAllowOrigin()).isEqualTo(ALLOWED);
        assertThat(preflight("https://other.example.org").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private ResponseEntity<String> getVersion(String origin) {
        return client().get().uri(VERSION_PATH).header(HttpHeaders.ORIGIN, origin)
                .exchange((request, response) -> ResponseEntity.status(response.getStatusCode())
                        .headers(response.getHeaders())
                        .body(response.bodyTo(String.class)));
    }

    private ResponseEntity<Void> preflight(String origin) {
        return client().method(HttpMethod.OPTIONS).uri(VERSION_PATH)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
                .exchange((request, response) -> ResponseEntity.status(response.getStatusCode())
                        .headers(response.getHeaders()).build());
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }
}
