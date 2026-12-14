package io.github.itech_mm.apiro.spring.webmvc;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.annotation.AnnotationUtils;

final class Annotations {

    private static final Method FIND_MERGED = optionalMethod(
            AnnotatedElementUtils.class, "findMergedAnnotation", AnnotatedElement.class, Class.class);
    private static final Method HAS_ANNOTATION = optionalMethod(
            AnnotatedElementUtils.class, "hasAnnotation", AnnotatedElement.class, Class.class);
    private static final Method IS_ANNOTATED_NAME = optionalMethod(
            AnnotatedElementUtils.class, "isAnnotated", AnnotatedElement.class, String.class);

    private Annotations() {
    }

    static Object value(Annotation annotation, String attribute) {
        try {
            Method method = annotation.annotationType().getMethod(attribute);
            method.setAccessible(true);
            return method.invoke(annotation);
        } catch (NoSuchMethodException absent) {
            return null;
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read " + attribute + " of " + annotation, error);
        }
    }

    static String string(Annotation annotation, String attribute) {
        Object result = value(annotation, attribute);
        if (result == null) {
            return null;
        }
        String text = result.toString();
        return text.isEmpty() ? null : text;
    }

    static Class<?> resolve(ResolvableType type, Class<?> fallback) {
        Class<?> resolved = type.resolve();
        return resolved != null ? resolved : fallback;
    }

    @SuppressWarnings("unchecked")
    static <A extends Annotation> A findMergedAnnotation(AnnotatedElement element, Class<A> annotationType) {
        if (FIND_MERGED != null) {
            return (A) invokeStatic(FIND_MERGED, element, annotationType);
        }
        if (element instanceof Method) {
            return AnnotationUtils.findAnnotation((Method) element, annotationType);
        }
        if (element instanceof Class) {
            return AnnotationUtils.findAnnotation((Class<?>) element, annotationType);
        }
        return element.getAnnotation(annotationType);
    }

    static boolean hasAnnotation(AnnotatedElement element, Class<? extends Annotation> annotationType) {
        if (HAS_ANNOTATION != null) {
            return Boolean.TRUE.equals(invokeStatic(HAS_ANNOTATION, element, annotationType));
        }
        if (IS_ANNOTATED_NAME != null) {
            return Boolean.TRUE.equals(invokeStatic(IS_ANNOTATED_NAME, element, annotationType.getName()));
        }
        return findMergedAnnotation(element, annotationType) != null;
    }

    private static Method optionalMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        try {
            return type.getMethod(name, parameterTypes);
        } catch (NoSuchMethodException absent) {
            return null;
        }
    }

    private static Object invokeStatic(Method method, Object... args) {
        try {
            return method.invoke(null, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot invoke " + method.getName(), error);
        }
    }
}
