# Spring Integration Guide

Apiro SDK supports three integration modes depending on your stack:

1. **Spring Boot Starter** (`apiro-spring-boot-starter`) — recommended for Spring Boot 2.7 through 4.1.
2. **Plain Spring MVC** (`apiro-spring-webmvc` + `@EnableApiro`) — for non-Boot Spring Framework 5.3 through 7.0 applications.
3. **Programmatic API** (`ManifestBuilder` + `ManifestJsonWriter` / `apiro-spec`) — for custom tooling, tests, or build-time generation.

---

## 1. Spring Boot Starter

Add `io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1` and set `apiro.enabled=true` in your dev profile.

`ApiroAutoConfiguration` is registered via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` and activates when both conditions hold:
- `apiro.enabled=true`
- `org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping` is on the classpath.

It imports `ApiroWebMvcConfiguration`, which registers:
- `ApiroSettings` — reads configuration properties and resolves context/servlet paths and token.
- `ApiroManifestService` — lazily builds and caches the manifest JSON from `requestMappingHandlerMapping` (and writes `apiro.export-file` when configured).
- `ApiroManifestController` — exposes `GET /apiro/manifest` protected by `X-Apiro-Token`.
- `ApiroStartup` — logs endpoint/token info on `ContextRefreshedEvent`, warns on non-dev profiles, and triggers `export()`.

---

## 2. Plain Spring MVC (`@EnableApiro`)

Add `io.github.itech-mm.apiro:apiro-spring-webmvc:1.0.1` and annotate one of your Spring `@Configuration` classes with `@EnableApiro`:

```java
import io.github.itech_mm.apiro.spring.webmvc.EnableApiro;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@Configuration
@EnableWebMvc
@EnableApiro
@PropertySource("classpath:apiro.properties")
public class ApiroConfig {
}
```

### Enabling only in development in plain Spring

Combine `@EnableApiro` with `@Profile("dev")` so the manifest controller is never registered in production contexts:

```java
@Configuration
@Profile("dev")
@EnableApiro
public class DevApiroConfig {
}
```

> **Note:** In plain Spring MVC, `@EnableApiro` imports `ApiroWebMvcConfiguration` unconditionally; gating it with `@Profile("dev")` is the recommended equivalent to `apiro.enabled=true`.

---

## 3. Programmatic Manifest Generation

You can build and serialize manifests directly inside an integration test or custom tool using `ManifestBuilder`, `RequestMappings`, and `ManifestJsonWriter`:

```java
import io.github.itech_mm.apiro.spec.Manifest;
import io.github.itech_mm.apiro.spec.ManifestValidator;
import io.github.itech_mm.apiro.spring.webmvc.ManifestBuilder;
import io.github.itech_mm.apiro.spring.webmvc.ManifestJsonWriter;
import io.github.itech_mm.apiro.spring.webmvc.RequestMappings;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;

ManifestBuilder.Result result = new ManifestBuilder()
        .applicationName("orders-service")
        .contextPath("/shop")
        .excludePackages(List.of("com.example.internal"))
        .authentication(List.of("bearer"))
        .build(RequestMappings.describe(handlerMapping.getHandlerMethods()));

Manifest manifest = result.getManifest();
List<String> warnings = result.getWarnings();

// Optional validation using apiro-spec
List<String> errors = ManifestValidator.validate(manifest);

// Deterministic canonical JSON output
String json = ManifestJsonWriter.write(manifest);
```

### Exporting a manifest during tests

A convenient pattern for CI or version-controlled API snapshots is enabling `apiro.export-file` in a `@SpringBootTest`:

```java
@SpringBootTest(properties = {
        "apiro.enabled=true",
        "apiro.export-file=target/apiro-manifest.json"
})
class ExportManifestTest {
    @Test
    void exportsManifest() {
        // Context startup automatically writes target/apiro-manifest.json
    }
}
```

---

## Dependency Hygiene Guarantee

Both `apiro-spring-webmvc` and `apiro-spring-boot-starter` enforce banned-dependency rules at build time (`maven-enforcer-plugin`) so they will **never** conflict with your application's JSON serializer or Servlet API version:

- No dependency on `com.fasterxml.jackson.*`, `tools.jackson.*`, or `com.google.code.gson` (manifest JSON is written by a self-contained deterministic writer).
- No dependency on `javax.servlet` or `jakarta.servlet` (compatible with both Spring Boot 2.x `javax` and Spring Boot 3.x/4.x `jakarta`).
- Optional reflection is used when inspecting Jackson (`@JsonProperty`, `@JsonIgnore`), Bean Validation (`javax.validation` / `jakarta.validation`), and Spring Security / JSR-250 annotations.
