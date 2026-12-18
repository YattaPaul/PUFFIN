package io.github.yattapaul.puffin.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.yattapaul.puffin.server.api.testmodel.SerializationTestModel;

/**
 * Checks how generated models appear in JSON responses (E-66, E-68): an optional field without a value is left out,
 * an optional list or map without entries is sent as {@code []} or {@code {}}, and a {@code nullable} field without
 * a value is sent as {@code null}. The test model comes from {@code src/test/openapi/test-models.yaml} and is
 * generated with the same settings as the API models.
 */
@WebMvcTest(GeneratedModelSerializationTest.TestModelController.class)
@Import(GeneratedModelSerializationTest.TestModelController.class)
class GeneratedModelSerializationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void fieldsWithoutValueFollowE66AndE68() {
        assertThat(mvc.get().uri("/test-model/without-values")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"name": "Puffin", "nullableNote": null, "tags": [], "labels": {}}
                        """);
    }

    @Test
    void fieldsWithValueAreSent() {
        assertThat(mvc.get().uri("/test-model/with-values")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"name": "Puffin", "note": "Hello", "nullableNote": "Hi", "tags": ["chat"],
                        "labels": {"team": "core"}}
                        """);
    }

    @RestController
    static class TestModelController {

        @GetMapping("/test-model/without-values")
        SerializationTestModel withoutValues() {
            return new SerializationTestModel("Puffin");
        }

        @GetMapping("/test-model/with-values")
        SerializationTestModel withValues() {
            return new SerializationTestModel("Puffin").note("Hello").nullableNote("Hi").tags(List.of("chat"))
                    .labels(Map.of("team", "core"));
        }
    }
}
