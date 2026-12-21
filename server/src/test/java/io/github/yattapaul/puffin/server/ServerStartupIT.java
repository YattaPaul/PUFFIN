package io.github.yattapaul.puffin.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.json.JsonContent;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.yaml.snakeyaml.Yaml;

import io.github.yattapaul.puffin.server.api.ApiContract;

/**
 * Starts the server application from the classpath against a real PostgreSQL, in the major version that the
 * build passes in the system property {@value #POSTGRES_VERSION_PROPERTY}. The version endpoint must report the
 * server version that the build passes in {@value #SERVER_VERSION_PROPERTY}. That the admin SPA and the server
 * version are in the packaged server jar is checked by {@link ServerPackageIT}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Testcontainers
class ServerStartupIT {

    private static final String POSTGRES_VERSION_PROPERTY = "puffin.it.postgres.version";
    private static final String SERVER_VERSION_PROPERTY = "puffin.server.version";
    private static final String VERSION_PATH = "/api/v1/version";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(postgresImage());

    @LocalServerPort
    private int port;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void flywayAppliesTheBaselineMigrationOnStartup() {
        var appliedVersions = jdbc.queryForList(
                "select version from flyway_schema_history where success order by installed_rank", String.class);

        assertThat(appliedVersions).containsExactly("1");
    }

    @Test
    void healthEndpointReportsUp() {
        Map<String, Object> health = client().get().uri("/actuator/health")
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });

        assertThat(health).containsEntry("status", "UP");
    }

    @Test
    void serverDeliversTheAdminSpa() {
        var response = client().get().uri("/admin/").accept(MediaType.TEXT_HTML).retrieve().toEntity(String.class);

        assertThat(response.getHeaders().getContentType()).isNotNull()
                .satisfies(type -> assertThat(type.isCompatibleWith(MediaType.TEXT_HTML)).isTrue());
        assertThat(response.getBody()).contains("<app-root");
    }

    @Test
    void databaseRunsThePostgresVersionTheBuildAskedFor() {
        var serverVersion = jdbc.queryForObject("show server_version", String.class);

        assertThat(serverVersion).startsWith(System.getProperty(POSTGRES_VERSION_PROPERTY) + ".");
    }

    @Test
    void versionEndpointAnswersWithoutSignInWithTheVersionsOnly() throws IOException {
        var response = getVersion();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(new JsonContent(response.getBody())).isStrictlyEqualTo("""
                {"serverVersion": "%s", "apiVersions": ["v1"], "specVersion": "%s"}
                """.formatted(serverVersion(), specifiedVersion()));
        assertThat(response.getHeaders().headerNames()).usingElementComparator(String.CASE_INSENSITIVE_ORDER)
                .doesNotContain(HttpHeaders.SERVER, "X-Powered-By");
    }

    @Test
    void versionEndpointMatchesTheApiSpecification() {
        assertThat(ApiContract.violations(HttpMethod.GET, VERSION_PATH, getVersion())).isEmpty();
    }

    private ResponseEntity<String> getVersion() {
        return client().get().uri(VERSION_PATH).retrieve().toEntity(String.class);
    }

    private RestClient client() {
        return RestClient.create("http://localhost:" + port);
    }

    private static String specifiedVersion() throws IOException {
        try (InputStream in = new ClassPathResource("openapi/openapi.yaml").getInputStream()) {
            Map<String, Map<String, Object>> specification = new Yaml().load(in);
            return (String) specification.get("info").get("version");
        }
    }

    private static String serverVersion() {
        String version = System.getProperty(SERVER_VERSION_PROPERTY);
        if (version == null) {
            throw new IllegalStateException("System property " + SERVER_VERSION_PROPERTY + " is not set. Run this"
                    + " test with ./mvnw verify, which sets it, or set it to the version in server/pom.xml.");
        }
        return version;
    }

    private static String postgresImage() {
        String version = System.getProperty(POSTGRES_VERSION_PROPERTY);
        if (version == null) {
            throw new IllegalStateException("System property " + POSTGRES_VERSION_PROPERTY + " is not set. Run this"
                    + " test with ./mvnw verify, which sets it, or set it to a PostgreSQL major version such as 18.");
        }
        return "postgres:" + version + "-alpine";
    }
}
