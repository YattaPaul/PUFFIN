package io.github.yattapaul.puffin.server.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Cross-origin requests to the API, with {@code https://chat.example.org} as the allowed web client address. A
 * test endpoint stands in for the API, so the test does not depend on its operations. That the running server
 * behaves the same is checked by {@code CrossOriginIT}.
 */
@WebMvcTest(ApiCorsConfigurationTest.TestApi.class)
@Import(ApiCorsConfigurationTest.TestApi.class)
@TestPropertySource(properties = "puffin.cors.allowed-origins=https://chat.example.org")
class ApiCorsConfigurationTest {

    private static final String ALLOWED = "https://chat.example.org";
    private static final String OTHER = "https://other.example.org";

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private TestApi api;

    @BeforeEach
    void resetCalls() {
        api.calls.set(0);
    }

    @Test
    void requestFromTheAllowedAddressMayReadTheAnswer() {
        assertThat(mvc.get().uri("/api/test").header(HttpHeaders.ORIGIN, ALLOWED)).hasStatusOk()
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED)
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
        assertThat(api.calls).hasValue(1);
    }

    @Test
    void requestFromAnotherAddressIsRejectedBeforeItReachesTheApi() {
        assertThat(mvc.post().uri("/api/test").header(HttpHeaders.ORIGIN, OTHER)).hasStatus(403)
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)
                .bodyText().isEqualTo("Invalid CORS request");
        assertThat(api.calls).hasValue(0);
    }

    @Test
    void addressThatOnlyStartsLikeTheAllowedOneIsRejected() {
        assertThat(mvc.get().uri("/api/test").header(HttpHeaders.ORIGIN, ALLOWED + ".evil.example")).hasStatus(403);
        assertThat(mvc.get().uri("/api/test").header(HttpHeaders.ORIGIN, "http://chat.example.org")).hasStatus(403);
        assertThat(api.calls).hasValue(0);
    }

    @Test
    void preflightFromTheAllowedAddressAllowsTheRequest() {
        assertThat(preflight(ALLOWED)).hasStatusOk()
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, ALLOWED)
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true")
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "GET,HEAD,POST,PUT,PATCH,DELETE")
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "content-type");
        assertThat(api.calls).hasValue(0);
    }

    @Test
    void preflightFromAnotherAddressIsRejected() {
        assertThat(preflight(OTHER)).hasStatus(403).doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }

    @Test
    void requestWithoutOriginIsNoCrossOriginRequest() {
        assertThat(mvc.post().uri("/api/test")).hasStatusOk()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
        assertThat(api.calls).hasValue(1);
    }

    @Test
    void requestFromTheServersOwnAddressIsNoCrossOriginRequest() {
        assertThat(mvc.post().uri("http://puffin.example.org/api/test")
                .header(HttpHeaders.ORIGIN, "http://puffin.example.org")).hasStatusOk()
                .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
        assertThat(api.calls).hasValue(1);
    }

    private MockMvcTester.MockMvcRequestBuilder preflight(String origin) {
        return mvc.method(HttpMethod.OPTIONS).uri("/api/test")
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type");
    }

    /** Without allowed addresses, as when web client and API are under one domain (E-33). */
    @Nested
    @TestPropertySource(properties = "puffin.cors.allowed-origins=")
    class WithoutAllowedAddresses {

        // Own fields: the enclosing instance is injected from the enclosing class's context.
        @Autowired
        private MockMvcTester defaultMvc;

        @Autowired
        private TestApi defaultApi;

        @BeforeEach
        void resetCalls() {
            defaultApi.calls.set(0);
        }

        @Test
        void everyCrossOriginRequestIsRejected() {
            assertThat(defaultMvc.get().uri("/api/test").header(HttpHeaders.ORIGIN, ALLOWED)).hasStatus(403);
            assertThat(defaultMvc.method(HttpMethod.OPTIONS).uri("/api/test").header(HttpHeaders.ORIGIN, ALLOWED)
                    .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")).hasStatus(403);
            assertThat(defaultApi.calls).hasValue(0);
        }

        @Test
        void requestWithoutOriginPasses() {
            assertThat(defaultMvc.get().uri("/api/test")).hasStatusOk();
            assertThat(defaultApi.calls).hasValue(1);
        }
    }

    @RestController
    static class TestApi {

        final AtomicInteger calls = new AtomicInteger();

        @GetMapping("/api/test")
        ResponseEntity<String> read() {
            calls.incrementAndGet();
            return ResponseEntity.ok("read");
        }

        @PostMapping("/api/test")
        ResponseEntity<String> change() {
            calls.incrementAndGet();
            return ResponseEntity.ok("changed");
        }
    }
}
