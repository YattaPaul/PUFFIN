package io.github.yattapaul.puffin.server.web;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Lets web clients under the addresses in {@link CorsProperties} call the API from another origin (E-33). The
 * server rejects a cross-origin request to the API from any other address with status 403, before the request
 * reaches the API. Without allowed addresses, it rejects every cross-origin request to the API.
 * <p>
 * Credentials are allowed, so that a web client under another domain can use its session cookie (E-34). Methods and
 * request headers are not restricted here: the addresses are trusted by the operator, and the API itself decides
 * which requests it accepts.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(CorsProperties.class)
class ApiCorsConfiguration implements WebMvcConfigurer {

    static final String API_PATHS = "/api/**";

    private final CorsProperties properties;

    ApiCorsConfiguration(CorsProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping(API_PATHS)
                .allowedOrigins(properties.allowedOrigins().toArray(String[]::new))
                .allowedMethods("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE")
                .allowedHeaders("*")
                .allowCredentials(true);
    }
}
