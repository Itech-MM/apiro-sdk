package io.github.itech_mm.apiro.spring.webmvc;

import io.github.itech_mm.apiro.spec.ErrorResponse;
import io.github.itech_mm.apiro.spec.Handler;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.ExceptionHandler;

final class ErrorReader {
    private final ResponseReader responses;

    ErrorReader(SchemaMapper schemas) {
        this.responses = new ResponseReader(schemas);
    }

    List<ErrorResponse> read(Class<?> advice) {
        List<ErrorResponse> found = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Class<?> each = advice; each != null && each != Object.class; each = each.getSuperclass()) {
            for (Method method : each.getDeclaredMethods()) {
                if (method.isBridge() || method.isSynthetic()) {
                    continue;
                }
                ExceptionHandler declared = AnnotatedElementUtils.findMergedAnnotation(method, ExceptionHandler.class);
                if (declared == null || !seen.add(signature(method))) {
                    continue;
                }
                found.addAll(read(advice, method, exceptions(declared, method)));
            }
        }
        return found;
    }

    private List<ErrorResponse> read(Class<?> advice, Method method, List<Class<?>> exceptions) {
        ResponseReader.Result result = responses.read(advice, method, Collections.<String>emptySet());
        Handler handler = new Handler().setClassName(method.getDeclaringClass().getName())
                .setMethodName(method.getName()).setParameterTypes(parameterTypes(method));
        List<ErrorResponse> errors = new ArrayList<>();
        for (Class<?> exception : exceptions) {
            errors.add(new ErrorResponse().setException(exception.getName()).setStatus(result.status())
                    .setContentType(result.contentType()).setSchema(result.schema()).setHandler(handler));
        }
        return errors;
    }

    private static List<Class<?>> exceptions(ExceptionHandler declared, Method method) {
        List<Class<?>> exceptions = new ArrayList<>();
        for (Class<?> type : declared.value()) {
            exceptions.add(type);
        }
        if (exceptions.isEmpty()) {
            for (Class<?> type : method.getParameterTypes()) {
                if (Throwable.class.isAssignableFrom(type)) {
                    exceptions.add(type);
                }
            }
        }
        return exceptions;
    }

    private static List<String> parameterTypes(Method method) {
        List<String> types = new ArrayList<>();
        for (Class<?> type : method.getParameterTypes()) {
            types.add(type.getTypeName());
        }
        return types;
    }

    private static String signature(Method method) {
        return method.getName() + parameterTypes(method);
    }
}
