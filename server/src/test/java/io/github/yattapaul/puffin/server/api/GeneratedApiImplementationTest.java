package io.github.yattapaul.puffin.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fails the build when the OpenAPI specification gains an API that no controller implements.
 * A new operation in an existing API already fails compilation (skipDefaultInterface).
 */
class GeneratedApiImplementationTest {

    private static final String GENERATED_API_PACKAGE = "io.github.yattapaul.puffin.server.api";
    private static final String SERVER_PACKAGE = "io.github.yattapaul.puffin.server";

    private static final String FIXTURE_PACKAGE = "io.github.yattapaul.puffin.apiguardfixture";

    @Test
    void everyGeneratedApiHasARestController() {
        assertThat(unimplementedApis(GENERATED_API_PACKAGE, SERVER_PACKAGE)).isEmpty();
    }

    @Test
    void guardReportsAnApiWithoutRestController() {
        assertThat(unimplementedApis(FIXTURE_PACKAGE, FIXTURE_PACKAGE))
                .containsExactly(FIXTURE_PACKAGE + ".UnimplementedApi");
    }

    static Set<String> unimplementedApis(String apiPackage, String controllerPackage) {
        Set<Class<?>> controllers = restControllers(controllerPackage);
        return apiInterfaces(apiPackage).stream()
                .filter(api -> controllers.stream().noneMatch(api::isAssignableFrom))
                .map(Class::getName)
                .collect(Collectors.toSet());
    }

    private static Set<Class<?>> apiInterfaces(String apiPackage) {
        var scanner = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                return beanDefinition.getMetadata().isInterface();
            }
        };
        scanner.addIncludeFilter((reader, factory) -> true);
        return scanner.findCandidateComponents(apiPackage).stream()
                .map(definition -> load(definition.getBeanClassName()))
                .filter(type -> type.getPackageName().equals(apiPackage))
                .filter(type -> type.getSimpleName().endsWith("Api"))
                .collect(Collectors.toSet());
    }

    private static Set<Class<?>> restControllers(String controllerPackage) {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        return scanner.findCandidateComponents(controllerPackage).stream()
                .map(definition -> load(definition.getBeanClassName()))
                .collect(Collectors.toSet());
    }

    private static Class<?> load(String className) {
        return ClassUtils.resolveClassName(className, GeneratedApiImplementationTest.class.getClassLoader());
    }
}
