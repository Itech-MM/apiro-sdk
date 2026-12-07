package io.github.itech_mm.apiro.spring.webmvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.itech_mm.apiro.spec.Endpoint;
import io.github.itech_mm.apiro.spec.ErrorResponse;
import io.github.itech_mm.apiro.spec.Manifest;
import io.github.itech_mm.apiro.spec.ManifestValidator;
import io.github.itech_mm.apiro.spec.Response;
import io.github.itech_mm.apiro.spec.SchemaType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.HandlerMethod;

class ResponseReaderTest {
    public static class Pet {
        public String name;
    }

    public static class Envelope<T> {
        public String code;
        public T data;
    }

    public static class Failure {
        public String code;
        public String message;
    }

    public static class MissingException extends RuntimeException {
    }

    public static class DeniedException extends RuntimeException {
    }

    public static class BrokenException extends RuntimeException {
    }

    @RestController
    public static class Rest {
        public Pet get() {
            return new Pet();
        }

        @ResponseStatus(HttpStatus.CREATED)
        public Pet create() {
            return new Pet();
        }

        public void nothing() {
        }

        @ResponseStatus(HttpStatus.NO_CONTENT)
        public void remove() {
        }

        public ResponseEntity<Pet> entity() {
            return null;
        }

        public ResponseEntity<Void> entityWithoutBody() {
            return null;
        }

        public CompletableFuture<Pet> future() {
            return null;
        }

        public Optional<Pet> optional() {
            return Optional.empty();
        }

        public Callable<List<Pet>> callable() {
            return null;
        }

        public String text() {
            return "ok";
        }

        public Envelope<Pet> wrapped() {
            return null;
        }
    }

    @Controller
    public static class Views {
        public String page() {
            return "home";
        }

        @ResponseBody
        public Pet json() {
            return new Pet();
        }
    }

    @RestControllerAdvice
    public static class Advice {
        @ExceptionHandler(MissingException.class)
        @ResponseStatus(HttpStatus.NOT_FOUND)
        public Failure missing() {
            return new Failure();
        }

        @ExceptionHandler
        public Envelope<Failure> denied(DeniedException error) {
            return null;
        }

        @ExceptionHandler(BrokenException.class)
        public ResponseEntity<Failure> broken() {
            return null;
        }
    }

    @ControllerAdvice
    public static class ViewAdvice {
        @ExceptionHandler(IllegalStateException.class)
        public String problem() {
            return "error";
        }
    }

    private static MappingDescription mapping(Object bean, String name) throws NoSuchMethodException {
        return new MappingDescription(new HandlerMethod(bean, bean.getClass().getMethod(name)))
                .patterns("/" + name).methods("GET");
    }

    private static Endpoint endpoint(Object bean, String name) throws NoSuchMethodException {
        return build(Collections.singletonList(mapping(bean, name)), Collections.<Class<?>>emptyList())
                .getEndpoints().get(0);
    }

    private static Manifest build(List<MappingDescription> mappings, List<Class<?>> advice) {
        ManifestBuilder.Result result = new ManifestBuilder().build(mappings, advice);
        assertEquals(Collections.emptyList(), result.getWarnings());
        assertEquals(Collections.emptyList(), ManifestValidator.validateCanonical(result.getManifest()));
        return result.getManifest();
    }

    private static Response only(Endpoint endpoint) {
        assertEquals(1, endpoint.getResponses().size());
        return endpoint.getResponses().get(0);
    }

    @Test
    void returnTypeBecomesAJsonResponseWithASharedSchema() throws NoSuchMethodException {
        Manifest manifest = build(Collections.singletonList(mapping(new Rest(), "get")),
                Collections.<Class<?>>emptyList());
        Response response = only(manifest.getEndpoints().get(0));
        assertEquals(200, response.getStatus());
        assertEquals("application/json", response.getContentType());
        assertTrue(manifest.getSchemas().containsKey(response.getSchema().getRef()));
    }

    @Test
    void declaredStatusIsUsedWhateverItsValue() throws NoSuchMethodException {
        assertEquals(201, only(endpoint(new Rest(), "create")).getStatus());
        Response removed = only(endpoint(new Rest(), "remove"));
        assertEquals(204, removed.getStatus());
        assertNull(removed.getSchema());
        assertNull(removed.getContentType());
    }

    @Test
    void voidMeansNoBodyAndStatus200() throws NoSuchMethodException {
        Response response = only(endpoint(new Rest(), "nothing"));
        assertEquals(200, response.getStatus());
        assertNull(response.getSchema());
        assertNull(response.getContentType());
    }

    @Test
    void wrappersAreUnwrapped() throws NoSuchMethodException {
        for (String name : Arrays.asList("entity", "future", "optional")) {
            Response response = only(endpoint(new Rest(), name));
            assertEquals(200, response.getStatus(), name);
            assertTrue(response.getSchema().getRef() != null, name);
        }
        Response list = only(endpoint(new Rest(), "callable"));
        assertEquals(SchemaType.ARRAY, list.getSchema().getType());
        assertNull(only(endpoint(new Rest(), "entityWithoutBody")).getSchema());
    }

    @Test
    void plainTextReturnHasNoContentType() throws NoSuchMethodException {
        Response response = only(endpoint(new Rest(), "text"));
        assertEquals(SchemaType.STRING, response.getSchema().getType());
        assertNull(response.getContentType());
    }

    @Test
    void producesDecidesTheContentType() throws NoSuchMethodException {
        MappingDescription mapping = mapping(new Rest(), "text");
        mapping.getProduces().add("text/plain");
        Manifest manifest = build(Collections.singletonList(mapping), Collections.<Class<?>>emptyList());
        assertEquals("text/plain", only(manifest.getEndpoints().get(0)).getContentType());
    }

    @Test
    void wrapperTypesKeepTheirEnvelopeFields() throws NoSuchMethodException {
        Manifest manifest = build(Collections.singletonList(mapping(new Rest(), "wrapped")),
                Collections.<Class<?>>emptyList());
        String ref = only(manifest.getEndpoints().get(0)).getSchema().getRef();
        assertTrue(manifest.getSchemas().get(ref).getProperties().containsKey("code"));
        assertTrue(manifest.getSchemas().get(ref).getProperties().containsKey("data"));
    }

    @Test
    void viewControllersDeclareNoBodyUnlessResponseBodyIsPresent() throws NoSuchMethodException {
        assertNull(only(endpoint(new Views(), "page")).getSchema());
        assertTrue(only(endpoint(new Views(), "json")).getSchema() != null);
    }

    @Test
    void errorHandlersBecomeGlobalErrorsSortedByException() {
        Manifest manifest = build(Collections.<MappingDescription>emptyList(),
                Arrays.<Class<?>>asList(Advice.class));
        List<ErrorResponse> errors = manifest.getErrors();
        assertEquals(3, errors.size());
        List<String> names = new ArrayList<>();
        for (ErrorResponse error : errors) {
            names.add(error.getException());
        }
        List<String> sorted = new ArrayList<>(names);
        Collections.sort(sorted);
        assertEquals(sorted, names);
    }

    @Test
    void errorStatusIsDeclaredDefaultedOrUnknown() {
        Manifest manifest = build(Collections.<MappingDescription>emptyList(),
                Arrays.<Class<?>>asList(Advice.class));
        for (ErrorResponse error : manifest.getErrors()) {
            if (error.getException().equals(MissingException.class.getName())) {
                assertEquals(Integer.valueOf(404), error.getStatus());
            } else if (error.getException().equals(DeniedException.class.getName())) {
                assertEquals(Integer.valueOf(200), error.getStatus());
                assertEquals("application/json", error.getContentType());
            } else {
                assertEquals(BrokenException.class.getName(), error.getException());
                assertNull(error.getStatus());
                assertTrue(error.getSchema() != null);
            }
        }
    }

    @Test
    void exceptionIsTakenFromTheParameterWhenNotDeclared() {
        Manifest manifest = build(Collections.<MappingDescription>emptyList(),
                Arrays.<Class<?>>asList(Advice.class));
        boolean found = false;
        for (ErrorResponse error : manifest.getErrors()) {
            if (error.getException().equals(DeniedException.class.getName())) {
                found = true;
                assertEquals("denied", error.getHandler().getMethodName());
                assertEquals(Arrays.asList(DeniedException.class.getName()), error.getHandler().getParameterTypes());
            }
        }
        assertTrue(found);
    }

    @Test
    void viewAdviceDeclaresNoBody() {
        Manifest manifest = build(Collections.<MappingDescription>emptyList(),
                Arrays.<Class<?>>asList(ViewAdvice.class));
        assertEquals(1, manifest.getErrors().size());
        assertNull(manifest.getErrors().get(0).getSchema());
        assertEquals(Integer.valueOf(200), manifest.getErrors().get(0).getStatus());
    }

    @Test
    void springOwnAndExcludedAdviceIsSkipped() {
        ManifestBuilder.Result result = new ManifestBuilder()
                .excludePackages(Collections.singletonList("io.github.itech_mm"))
                .build(Collections.<MappingDescription>emptyList(), Arrays.<Class<?>>asList(Advice.class));
        assertTrue(result.getManifest().getErrors().isEmpty());
    }
}
