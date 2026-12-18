package io.github.yattapaul.puffin.server.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.env.SystemEnvironmentPropertySource;

class CorsPropertiesTest {

    @Test
    void environmentVariableListsTheAddresses() {
        var environment = new SystemEnvironmentPropertySource(
                StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME,
                Map.of("PUFFIN_CORS_ALLOWED_ORIGINS", "https://chat.example.org,http://localhost:8081"));

        var properties = new Binder(ConfigurationPropertySources.from(environment))
                .bind("puffin.cors", CorsProperties.class).get();

        assertThat(properties.allowedOrigins()).containsExactly("https://chat.example.org", "http://localhost:8081");
    }

    @Test
    void withoutAddressesNoOriginIsAllowed() {
        assertThat(new CorsProperties(null).allowedOrigins()).isEmpty();
        assertThat(new CorsProperties(List.of()).allowedOrigins()).isEmpty();
    }

    @Test
    void addressesAreWrittenAsBrowsersSendThem() {
        var properties = new CorsProperties(List.of(" HTTPS://Chat.Example.org/ ", "https://chat.example.org:443",
                "http://chat.example.org:80", "http://localhost:8081", "http://[::1]:8081", "", "https://10.0.0.5:8443"));

        assertThat(properties.allowedOrigins()).containsExactly("https://chat.example.org", "http://chat.example.org",
                "http://localhost:8081", "http://[::1]:8081", "https://10.0.0.5:8443");
    }

    @ParameterizedTest
    @ValueSource(strings = {"*", "null", "https://*.example.org", "https://*", "chat.example.org",
            "localhost:8081", "//chat.example.org", "ftp://chat.example.org", "https:chat.example.org",
            "https://chat.example.org/app", "https://chat.example.org/?x=1", "https://chat.example.org#chat",
            "https://user@chat.example.org", "https://chat.example.org:0", "https://chat.example.org:65536",
            "https://chat example.org"})
    void anythingButAnOriginIsRefused(String address) {
        assertThatIllegalArgumentException().isThrownBy(() -> new CorsProperties(List.of(address)))
                .withMessageStartingWith("'" + address + "' is not a web client address.");
    }

    @Test
    void serverDoesNotStartWithAWildcard() {
        new ApplicationContextRunner()
                .withUserConfiguration(ApiCorsConfiguration.class)
                .withPropertyValues("puffin.cors.allowed-origins=https://chat.example.org,*")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .rootCause().hasMessageStartingWith("'*' is not a web client address."));
    }

    @Test
    void serverStartsWithValidAddresses() {
        new ApplicationContextRunner()
                .withUserConfiguration(ApiCorsConfiguration.class)
                .withPropertyValues("puffin.cors.allowed-origins=https://chat.example.org,http://localhost:8081")
                .run(context -> assertThat(context.getBean(CorsProperties.class).allowedOrigins())
                        .containsExactly("https://chat.example.org", "http://localhost:8081"));
    }
}
