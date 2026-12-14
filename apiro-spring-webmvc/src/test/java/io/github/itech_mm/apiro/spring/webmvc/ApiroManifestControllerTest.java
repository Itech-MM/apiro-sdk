package io.github.itech_mm.apiro.spring.webmvc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.core.ResolvableType;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

class ApiroManifestControllerTest {

    @RestController
    @ResponseStatus(HttpStatus.ACCEPTED)
    static class SampleController {
        @SuppressWarnings("unused")
        public void handle(@RequestParam(value = "q") String query) {
        }
    }

    @Retention(RetentionPolicy.RUNTIME)
    @interface Marker {
        String value();
    }

    @Marker("ok")
    static class Marked {
    }

    @Test
    void rejectsMissingOrInvalidTokenWithNoStoreHeader() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("test",
                Collections.<String, Object>singletonMap("apiro.token", "secret-token")));
        ApiroSettings settings = ApiroSettings.from(env);
        ApiroManifestController controller = new ApiroManifestController(
                new ApiroManifestService(new StaticApplicationContext(), settings), settings);

        ResponseEntity<byte[]> missing = controller.manifest(null);
        assertEquals(HttpStatus.UNAUTHORIZED, missing.getStatusCode());
        assertEquals("no-store", missing.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
        assertNull(missing.getBody());

        ResponseEntity<byte[]> wrong = controller.manifest("wrong");
        assertEquals(HttpStatus.UNAUTHORIZED, wrong.getStatusCode());
        assertEquals("no-store", wrong.getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    }

    @Test
    void compatibilityHelpersWorkAcrossSpringVersions() {
        assertTrue(Annotations.hasAnnotation(SampleController.class, ResponseBody.class));
        assertFalse(Annotations.hasAnnotation(Marked.class, ResponseBody.class));

        ResponseStatus status = Annotations.findMergedAnnotation(SampleController.class, ResponseStatus.class);
        assertNotNull(status);
        assertEquals(HttpStatus.ACCEPTED, status.value());

        assertEquals("ok", Annotations.string(Marked.class.getAnnotation(Marker.class), "value"));
        assertEquals(Object.class, Annotations.resolve(ResolvableType.forClass(String.class).getGeneric(0), Object.class));
        assertEquals(String.class, Annotations.resolve(ResolvableType.forClass(String.class), Object.class));
    }
}
