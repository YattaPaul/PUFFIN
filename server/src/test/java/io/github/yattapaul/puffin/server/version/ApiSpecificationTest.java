package io.github.yattapaul.puffin.server.version;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

class ApiSpecificationTest {

    @Test
    void readsTheVersionOfTheSpecificationOnTheClasspath() throws IOException {
        assertThat(new VersionConfiguration().apiSpecification().version())
                .isEqualTo(((Map<?, ?>) specification().get("info")).get("version"));
    }

    @Test
    void pathOfTheSpecificationHoldsItsMajorVersion() throws IOException {
        var servers = (List<?>) specification().get("servers");

        assertThat(servers).singleElement()
                .extracting(server -> ((Map<?, ?>) server).get("url"))
                .isEqualTo("/api/" + new VersionConfiguration().apiSpecification().pathVersion());
    }

    @ParameterizedTest
    @CsvSource({"1.0.0, v1", "2.13.4-rc.1, v2", "10.0.0, v10", "0.9.0, v0"})
    void pathVersionIsTheMajorVersion(String version, String pathVersion) {
        assertThat(new ApiSpecification(version).pathVersion()).isEqualTo(pathVersion);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "1", "v1.0.0", "01.0.0", "one.0.0"})
    void rejectsAVersionWithoutMajorVersion(String version) {
        assertThatIllegalArgumentException().isThrownBy(() -> new ApiSpecification(version))
                .withMessageContaining("Not a version of the API specification");
    }

    @Test
    void loadFailsForASpecificationWithoutVersion() {
        var specification = new ByteArrayResource("""
                openapi: 3.0.3
                info:
                  title: Without version
                """.getBytes(StandardCharsets.UTF_8), "fixture");

        assertThatIllegalStateException().isThrownBy(() -> ApiSpecification.load(specification))
                .withMessageContaining("has no info.version");
    }

    @Test
    void loadFailsWithoutSpecification() {
        assertThatIllegalStateException()
                .isThrownBy(() -> ApiSpecification.load(new ClassPathResource("openapi/missing.yaml")));
    }

    private static Map<String, Object> specification() throws IOException {
        try (InputStream in = new ClassPathResource(ApiSpecification.CLASSPATH_LOCATION).getInputStream()) {
            return new Yaml().load(in);
        }
    }
}
