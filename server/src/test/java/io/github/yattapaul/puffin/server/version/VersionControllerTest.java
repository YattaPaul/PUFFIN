package io.github.yattapaul.puffin.server.version;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import io.github.yattapaul.puffin.server.api.ApiContract;

/**
 * {@code GET /api/v1/version} with a server version and a specification version that the test sets. That the
 * running server reports its real versions is checked by {@code ServerStartupIT}.
 */
@WebMvcTest(VersionController.class)
@Import(VersionControllerTest.Versions.class)
class VersionControllerTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void answersWithTheVersionsAndNothingElse() {
        assertThat(mvc.get().uri("/api/v1/version")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"serverVersion": "0.2.0-dev.14", "apiVersions": ["v1"], "specVersion": "1.3.0"}
                        """);
    }

    @Test
    void answerMatchesTheApiSpecification() {
        var exchange = mvc.get().uri("/api/v1/version").exchange().getMvcResult();

        assertThat(ApiContract.violations(exchange)).isEmpty();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Versions {

        @Bean
        BuildProperties buildProperties() {
            var build = new Properties();
            build.setProperty("version", "0.2.0-dev.14");
            return new BuildProperties(build);
        }

        @Bean
        ApiSpecification apiSpecification() {
            return new ApiSpecification("1.3.0");
        }
    }
}
