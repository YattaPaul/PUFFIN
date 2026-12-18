package io.github.yattapaul.puffin.server.version;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

@Configuration(proxyBeanMethods = false)
class VersionConfiguration {

    @Bean
    ApiSpecification apiSpecification() {
        return ApiSpecification.load(new ClassPathResource(ApiSpecification.CLASSPATH_LOCATION));
    }
}
