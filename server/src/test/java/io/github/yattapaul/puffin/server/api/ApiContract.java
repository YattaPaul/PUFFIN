package io.github.yattapaul.puffin.server.api;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;

import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MvcResult;

import com.atlassian.oai.validator.OpenApiInteractionValidator;
import com.atlassian.oai.validator.model.Request;
import com.atlassian.oai.validator.model.Response;
import com.atlassian.oai.validator.model.SimpleRequest;
import com.atlassian.oai.validator.model.SimpleResponse;
import com.atlassian.oai.validator.report.ValidationReport;

/**
 * Contract check of the API (E-32): checks a request and the server's response against the API specification,
 * {@code api/openapi.yaml}. The specification must define the operation, the response status and its content
 * type, and the body must match the schema, without fields that the schema does not define. Response headers that
 * the specification does not define are not checked.
 * <p>
 * The contract test of each operation runs its exchanges through {@link #violations}, so any difference between
 * what the server does and what the specification says fails the build.
 */
public final class ApiContract {

    private static final String SPECIFICATION = "openapi/openapi.yaml";

    private static final OpenApiInteractionValidator VALIDATOR = OpenApiInteractionValidator
            .createForInlineApiSpecification(read(SPECIFICATION))
            .build();

    private ApiContract() {
    }

    /** Everything about an exchange of a MockMvc test that differs from the specification; empty if nothing does. */
    public static List<String> violations(MvcResult exchange) {
        return violations(request(exchange.getRequest()), response(exchange.getResponse()));
    }

    /** Everything about an exchange with a running server that differs from the specification. */
    public static List<String> violations(HttpMethod method, String path, ResponseEntity<String> response) {
        var checked = new SimpleResponse.Builder(response.getStatusCode().value());
        response.getHeaders().forEach(checked::withHeader);
        if (response.getBody() != null) {
            checked.withBody(response.getBody());
        }
        return violations(new SimpleRequest.Builder(method.name(), path).build(), checked.build());
    }

    static List<String> violations(Request request, Response response) {
        ValidationReport report = VALIDATOR.validate(request, response);
        return report.getMessages().stream()
                .filter(message -> message.getLevel() == ValidationReport.Level.ERROR)
                .map(message -> message.getKey() + ": " + message.getMessage())
                .toList();
    }

    private static Request request(MockHttpServletRequest servletRequest) {
        var request = new SimpleRequest.Builder(servletRequest.getMethod(), servletRequest.getRequestURI());
        Collections.list(servletRequest.getHeaderNames())
                .forEach(name -> request.withHeader(name, Collections.list(servletRequest.getHeaders(name))));
        // The API takes no form data, so every parameter of a request is a query parameter.
        servletRequest.getParameterMap().forEach(request::withQueryParam);
        byte[] body = servletRequest.getContentAsByteArray();
        if (body != null) {
            request.withBody(body);
        }
        return request.build();
    }

    private static Response response(MockHttpServletResponse servletResponse) {
        var response = new SimpleResponse.Builder(servletResponse.getStatus());
        servletResponse.getHeaderNames()
                .forEach(name -> response.withHeader(name, List.copyOf(servletResponse.getHeaders(name))));
        byte[] body = servletResponse.getContentAsByteArray();
        if (body.length > 0) {
            response.withBody(new String(body, StandardCharsets.UTF_8));
        }
        return response.build();
    }

    private static String read(String classpathLocation) {
        try {
            return new ClassPathResource(classpathLocation).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
