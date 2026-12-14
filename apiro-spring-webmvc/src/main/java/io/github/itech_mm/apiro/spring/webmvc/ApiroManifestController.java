package io.github.itech_mm.apiro.spring.webmvc;

import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

@Controller
public class ApiroManifestController {

    public static final String PATH = "/apiro/manifest";
    public static final String TOKEN_HEADER = "X-Apiro-Token";
    private static final MediaType JSON_UTF8 = new MediaType("application", "json", StandardCharsets.UTF_8);
    private static final boolean HAS_STATUS_INT = hasMethod(ResponseEntity.class, "status", int.class);

    private final ApiroManifestService service;
    private final ApiroSettings settings;

    public ApiroManifestController(ApiroManifestService service, ApiroSettings settings) {
        this.service = service;
        this.settings = settings;
    }

    @RequestMapping(value = PATH, method = RequestMethod.GET)
    public ResponseEntity<byte[]> manifest(@RequestHeader(value = TOKEN_HEADER, required = false) String token) {
        if (!settings.accepts(token)) {
            return buildResponse(null, null, HttpStatus.UNAUTHORIZED);
        }
        return buildResponse(service.json().getBytes(StandardCharsets.UTF_8), JSON_UTF8, HttpStatus.OK);
    }

    private static ResponseEntity<byte[]> buildResponse(byte[] body, MediaType contentType, HttpStatus status) {
        if (HAS_STATUS_INT) {
            ResponseEntity.BodyBuilder builder = ResponseEntity.status(status.value())
                    .header(HttpHeaders.CACHE_CONTROL, "no-store");
            if (contentType != null) {
                builder.contentType(contentType);
            }
            return body != null ? builder.body(body) : builder.build();
        }
        HttpHeaders headers = new HttpHeaders();
        headers.set(HttpHeaders.CACHE_CONTROL, "no-store");
        if (contentType != null) {
            headers.setContentType(contentType);
        }
        return constructEntity(body, headers, status);
    }

    @SuppressWarnings("unchecked")
    private static ResponseEntity<byte[]> constructEntity(byte[] body, HttpHeaders headers, HttpStatus status) {
        try {
            if (body == null) {
                Constructor<ResponseEntity> ctor = ResponseEntity.class
                        .getConstructor(MultiValueMap.class, HttpStatus.class);
                return ctor.newInstance(headers, status);
            }
            Constructor<ResponseEntity> ctor = ResponseEntity.class
                    .getConstructor(Object.class, MultiValueMap.class, HttpStatus.class);
            return ctor.newInstance(body, headers, status);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot build ResponseEntity", error);
        }
    }

    private static boolean hasMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        try {
            type.getMethod(name, parameterTypes);
            return true;
        } catch (NoSuchMethodException absent) {
            return false;
        }
    }
}
