# Spring integration guide

There are three ways to use Apiro SDK, depending on your stack:

1. Spring Boot starter (`apiro-spring-boot-starter`): recommended for Spring Boot 2.7 to 4.1.
2. Plain Spring MVC (`apiro-spring-webmvc` with `@EnableApiro` or XML bean registration): for Spring Framework 4.0 to 7.0 applications that don't use Boot.
3. Programmatic API (`ManifestBuilder`, `ManifestJsonWriter`, `apiro-spec`): for custom tooling, tests or build-time generation.

---

## 1. Spring Boot starter

Add `io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1` and set `apiro.enabled=true` in your dev profile.

`ApiroAutoConfiguration` is registered in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`. It activates when both of these are true:

- `apiro.enabled=true`
- `org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping` is on the classpath.

It imports `ApiroWebMvcConfiguration`, which registers:

- `ApiroSettings`, which reads the configuration properties and resolves the context path, servlet path and token.
- `ApiroManifestService`, which builds the manifest JSON from `requestMappingHandlerMapping` on first use, caches it, and writes `apiro.export-file` if configured.
- `ApiroManifestController`, which serves `GET /apiro/manifest`, protected by `X-Apiro-Token`.
- `ApiroStartup`, which logs endpoint and token info on `ContextRefreshedEvent`, warns about non-dev profiles and calls `export()`.

---

## 2. Plain Spring MVC (`@EnableApiro`)

Add `io.github.itech-mm.apiro:apiro-spring-webmvc:1.0.1` and put `@EnableApiro` on one of your Spring `@Configuration` classes:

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

### Enabling it only in development

Combine `@EnableApiro` with `@Profile("dev")` so the manifest controller is never registered in production:

```java
@Configuration
@Profile("dev")
@EnableApiro
public class DevApiroConfig {
}
```

> In plain Spring MVC, `@EnableApiro` always imports `ApiroWebMvcConfiguration`. Use `@Profile("dev")` in place of `apiro.enabled=true`.

### Spring 4 XML configuration

For legacy Spring 4 XML applications (`dispatcher-servlet.xml` with `<mvc:annotation-driven/>`), register `ApiroWebMvcConfiguration` inside a `dev` profile block alongside `<context:annotation-config/>`:

```xml
<beans profile="dev">
    <context:annotation-config/>
    <context:property-placeholder location="classpath:apiro.properties" ignore-unresolvable="true"/>
    <bean class="io.github.itech_mm.apiro.spring.webmvc.ApiroWebMvcConfiguration"/>
</beans>
```

---

## 3. Generating a manifest in code

You can build and serialize a manifest in an integration test or your own tool with `ManifestBuilder`, `RequestMappings` and `ManifestJsonWriter`:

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

If you want an API snapshot for CI or version control, set `apiro.export-file` in a `@SpringBootTest`:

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

## Dependencies

`apiro-spring-webmvc` and `apiro-spring-boot-starter` ban certain dependencies at build time with `maven-enforcer-plugin`, so they can't conflict with your application's JSON serializer or Servlet API version.

- No dependency on `com.fasterxml.jackson.*`, `tools.jackson.*` or `com.google.code.gson`. The manifest JSON is written by a built-in deterministic writer.
- No dependency on `javax.servlet` or `jakarta.servlet`, so they work with both Spring Boot 2.x (`javax`) and 3.x/4.x (`jakarta`).
- Jackson (`@JsonProperty`, `@JsonIgnore`), Bean Validation (`javax.validation` / `jakarta.validation`) and Spring Security / JSR-250 annotations are inspected with optional reflection.
