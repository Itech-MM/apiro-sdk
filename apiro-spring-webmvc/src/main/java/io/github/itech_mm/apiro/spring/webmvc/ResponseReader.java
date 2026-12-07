package io.github.itech_mm.apiro.spring.webmvc;

import io.github.itech_mm.apiro.spec.Schema;
import io.github.itech_mm.apiro.spec.SchemaType;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionStage;
import java.util.Optional;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpEntity;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.async.DeferredResult;
import org.springframework.web.context.request.async.WebAsyncTask;

final class ResponseReader {
    private static final int MAX_UNWRAP = 5;
    private static final String JSON = "application/json";
    private static final String[] STREAMING = {
            "org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter",
            "org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody"};

    static final class Result {
        private final Integer status;
        private final String contentType;
        private final Schema schema;

        private Result(Integer status, String contentType, Schema schema) {
            this.status = status;
            this.contentType = contentType;
            this.schema = schema;
        }

        Integer status() {
            return status;
        }

        String contentType() {
            return contentType;
        }

        Schema schema() {
            return schema;
        }
    }

    private final SchemaMapper schemas;

    ResponseReader(SchemaMapper schemas) {
        this.schemas = schemas;
    }

    Result read(Class<?> type, Method method, Collection<String> produces) {
        ResolvableType returned = ResolvableType.forMethodReturnType(method, type);
        boolean entity = false;
        for (int depth = 0; depth < MAX_UNWRAP; depth++) {
            Class<?> raw = returned.resolve();
            ResolvableType inner = raw == null ? null : inner(returned, raw);
            if (inner == null) {
                break;
            }
            entity |= HttpEntity.class.isAssignableFrom(raw);
            returned = inner;
        }
        Integer status = status(type, method, entity);
        Class<?> raw = returned.resolve();
        boolean none = raw == void.class || raw == Void.class;
        if (none || !(entity || hasBody(type, method))) {
            return new Result(status, null, null);
        }
        String declared = produces.isEmpty() ? null : produces.iterator().next();
        if (raw != null && isStreaming(raw)) {
            return new Result(status, declared, null);
        }
        Schema schema = schemas.map(returned);
        return new Result(status, declared != null ? declared : contentType(schema), schema);
    }

    private static ResolvableType inner(ResolvableType type, Class<?> raw) {
        if (raw == Optional.class) {
            return type.getGeneric(0);
        }
        if (HttpEntity.class.isAssignableFrom(raw)) {
            return type.as(HttpEntity.class).getGeneric(0);
        }
        if (Callable.class.isAssignableFrom(raw)) {
            return type.as(Callable.class).getGeneric(0);
        }
        if (CompletionStage.class.isAssignableFrom(raw)) {
            return type.as(CompletionStage.class).getGeneric(0);
        }
        if (DeferredResult.class.isAssignableFrom(raw)) {
            return type.as(DeferredResult.class).getGeneric(0);
        }
        if (WebAsyncTask.class.isAssignableFrom(raw)) {
            return type.as(WebAsyncTask.class).getGeneric(0);
        }
        return null;
    }

    private static Integer status(Class<?> type, Method method, boolean entity) {
        ResponseStatus found = AnnotatedElementUtils.findMergedAnnotation(method, ResponseStatus.class);
        if (found == null) {
            found = AnnotatedElementUtils.findMergedAnnotation(type, ResponseStatus.class);
        }
        if (found != null) {
            return found.code().value();
        }
        return entity ? null : Integer.valueOf(200);
    }

    private static boolean hasBody(Class<?> type, Method method) {
        return AnnotatedElementUtils.hasAnnotation(method, ResponseBody.class)
                || AnnotatedElementUtils.hasAnnotation(type, ResponseBody.class);
    }

    private static String contentType(Schema schema) {
        String type = schema.getType();
        if (schema.getRef() == null && type != null && !SchemaType.OBJECT.equals(type)
                && !SchemaType.ARRAY.equals(type) && !SchemaType.ANY.equals(type)) {
            return null;
        }
        return JSON;
    }

    private static boolean isStreaming(Class<?> raw) {
        for (String name : STREAMING) {
            if (named(raw, name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean named(Class<?> type, String name) {
        for (Class<?> each = type; each != null; each = each.getSuperclass()) {
            if (each.getName().equals(name)) {
                return true;
            }
            for (Class<?> implemented : each.getInterfaces()) {
                if (named(implemented, name)) {
                    return true;
                }
            }
        }
        return false;
    }
}
