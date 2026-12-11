package io.github.yattapaul.puffin.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.bind.annotation.RequestMapping;
import org.yaml.snakeyaml.Yaml;

/**
 * Fails the build when generated API code is left over from an older version of the specification,
 * for example after an API was removed from {@code api/openapi.yaml} and the build ran without clean.
 */
class GeneratedApiMatchesSpecificationTest {

    private static final String GENERATED_API_PACKAGE = "io.github.yattapaul.puffin.server.api";
    private static final String SPECIFICATION = "openapi/openapi.yaml";

    private static final String FIXTURE_PACKAGE = "io.github.yattapaul.puffin.staleapifixture";
    private static final String FIXTURE_SPECIFICATION = "stale-api-fixture.yaml";

    private static final Set<String> HTTP_METHODS =
            Set.of("get", "put", "post", "delete", "options", "head", "patch", "trace");

    @Test
    void everyGeneratedOperationIsInTheSpecification() {
        assertThat(operationsMissingFromSpecification(GENERATED_API_PACKAGE, SPECIFICATION)).isEmpty();
    }

    @Test
    void guardReportsAnOperationThatIsNotInTheSpecification() {
        assertThat(operationsMissingFromSpecification(FIXTURE_PACKAGE, FIXTURE_SPECIFICATION))
                .containsExactly("GET /removed");
    }

    static Set<String> operationsMissingFromSpecification(String apiPackage, String specification) {
        Set<String> specified = specifiedOperations(specification);
        return GeneratedApiImplementationTest.apiInterfaces(apiPackage).stream()
                .flatMap(api -> Arrays.stream(api.getDeclaredMethods()))
                .flatMap(GeneratedApiMatchesSpecificationTest::operations)
                .filter(operation -> !specified.contains(operation))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static Stream<String> operations(Method method) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
        if (mapping == null) {
            return Stream.empty();
        }
        return Arrays.stream(mapping.method())
                .flatMap(httpMethod -> Arrays.stream(mapping.path()).map(path -> httpMethod.name() + " " + path));
    }

    @SuppressWarnings("unchecked")
    private static Set<String> specifiedOperations(String specification) {
        var paths = (Map<String, Map<String, Object>>) load(specification).getOrDefault("paths", Map.of());
        return paths.entrySet().stream()
                .flatMap(path -> path.getValue().keySet().stream()
                        .filter(HTTP_METHODS::contains)
                        .map(httpMethod -> httpMethod.toUpperCase(Locale.ROOT) + " " + path.getKey()))
                .collect(Collectors.toSet());
    }

    private static Map<String, Object> load(String specification) {
        try (InputStream in = new ClassPathResource(specification).getInputStream()) {
            return new Yaml().load(in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
