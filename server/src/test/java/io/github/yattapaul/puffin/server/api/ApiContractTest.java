package io.github.yattapaul.puffin.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Shows that the contract check reports a server that answers differently from the API specification (E-32).
 * A fixture controller answers {@code GET /api/v1/version} with a given response, as a deviating implementation
 * would.
 */
class ApiContractTest {

    private static final String SPECIFIED_ANSWER = """
            {"serverVersion": "0.2.0-dev.14", "apiVersions": ["v1"], "specVersion": "1.0.0"}""";

    @Test
    void contractAcceptsAnAnswerAsSpecified() {
        assertThat(ApiContract.violations(exchange("/api/v1/version", json(SPECIFIED_ANSWER)))).isEmpty();
    }

    static Stream<Arguments> deviations() {
        return Stream.of(
                Arguments.of("a required field is missing",
                        json("""
                                {"serverVersion": "0.2.0", "apiVersions": ["v1"]}"""),
                        "validation.response.body.schema.required"),
                Arguments.of("a field the specification does not define",
                        json("""
                                {"serverVersion": "0.2.0", "apiVersions": ["v1"], "specVersion": "1.0.0",
                                "buildHost": "ci-runner-7"}"""),
                        "validation.response.body.schema.additionalProperties"),
                Arguments.of("a field has another type",
                        json("""
                                {"serverVersion": "0.2.0", "apiVersions": "v1", "specVersion": "1.0.0"}"""),
                        "validation.response.body.schema.type"),
                Arguments.of("a value does not match the pattern",
                        json("""
                                {"serverVersion": "0.2", "apiVersions": ["v1"], "specVersion": "1.0.0"}"""),
                        "validation.response.body.schema.pattern"),
                Arguments.of("a status the specification does not define",
                        ResponseEntity.status(201).contentType(MediaType.APPLICATION_JSON).body(SPECIFIED_ANSWER),
                        "validation.response.status.unknown"),
                Arguments.of("a content type the specification does not define",
                        ResponseEntity.ok().contentType(MediaType.TEXT_PLAIN).body("0.2.0"),
                        "validation.response.contentType.notAllowed"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("deviations")
    void contractReportsAnAnswerThatDeviatesFromTheSpecification(String deviation, ResponseEntity<String> answer,
            String expectedViolation) {
        assertThat(ApiContract.violations(exchange("/api/v1/version", answer)))
                .anyMatch(violation -> violation.startsWith(expectedViolation + ":"));
    }

    @Test
    void contractReportsAnOperationTheSpecificationDoesNotDefine() {
        assertThat(ApiContract.violations(exchange("/api/v1/build", json(SPECIFIED_ANSWER))))
                .anyMatch(violation -> violation.startsWith("validation.request.path.missing:"));
    }

    private static MvcResult exchange(String path, ResponseEntity<String> answer) {
        return MockMvcTester.of(new FixedAnswerController(answer)).get().uri(path).exchange().getMvcResult();
    }

    private static ResponseEntity<String> json(String body) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }

    @RestController
    static class FixedAnswerController {

        private final ResponseEntity<String> answer;

        FixedAnswerController(ResponseEntity<String> answer) {
            this.answer = answer;
        }

        @GetMapping({"/api/v1/version", "/api/v1/build"})
        ResponseEntity<String> answer() {
            return answer;
        }
    }
}
