package io.github.yattapaul.puffin.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.yattapaul.puffin.server.api.testmodel.SerializationTestModel;

/**
 * Checks how generated models appear in JSON responses (E-66). The test model comes from
 * {@code src/test/openapi/test-models.yaml} and is generated with the same settings as the API models.
 */
@WebMvcTest
@Import(GeneratedModelSerializationTest.TestModelController.class)
class GeneratedModelSerializationTest {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void unsetOptionalFieldIsLeftOutInsteadOfSentAsNull() {
        assertThat(mvc.get().uri("/test-model/without-note")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"name": "Puffin", "nullableNote": null}
                        """);
    }

    @Test
    void setOptionalFieldIsSent() {
        assertThat(mvc.get().uri("/test-model/with-note")).hasStatusOk()
                .bodyJson().isStrictlyEqualTo("""
                        {"name": "Puffin", "note": "Hello", "nullableNote": null}
                        """);
    }

    @RestController
    static class TestModelController {

        @GetMapping("/test-model/without-note")
        SerializationTestModel withoutNote() {
            return new SerializationTestModel("Puffin");
        }

        @GetMapping("/test-model/with-note")
        SerializationTestModel withNote() {
            return new SerializationTestModel("Puffin").note("Hello");
        }
    }
}
