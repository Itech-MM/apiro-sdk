# Apiro SDK

[![Maven Central](https://img.shields.io/maven-central/v/io.github.itech-mm.apiro/apiro-spring-boot-starter?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.itech-mm.apiro/apiro-spring-boot-starter)
[![Build](https://github.com/Itech-MM/apiro-sdk/actions/workflows/build.yml/badge.svg)](https://github.com/Itech-MM/apiro-sdk/actions/workflows/build.yml)
[![Java](https://img.shields.io/badge/Java-8%2B-orange)](#compatibility-matrix)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

**Apiro SDK** inspects your Spring MVC / Spring Boot controllers at runtime and exposes a deterministic, token-protected endpoint manifest at `GET /apiro/manifest` (and optionally writes it to disk) so **[Apiro Desktop & CLI](https://github.com/flexitech-mm/apiro)** can import and sync your API routes, parameters, request schemas, validation rules, and security metadata without maintaining separate spec files.

---

## Why Apiro SDK?

- **Zero transitive bloat:** `apiro-spec` has zero dependencies; `apiro-spring-webmvc` and `apiro-spring-boot-starter` do **not** pull in Jackson, Gson, Servlet API (`javax.servlet` / `jakarta.servlet`), or JavaFX (enforced in CI via `maven-enforcer-plugin`).
- **One bytecode artifact across Spring generations:** Compiled to **Java 8** bytecode and tested in CI across **Spring Boot 2.7 – 4.1** and **Spring Framework 5.3 – 7.0**.
- **Safe by default:** Disabled unless `apiro.enabled=true` is explicitly set, protected by constant-time `X-Apiro-Token` verification (with an auto-generated random token if unset), `Cache-Control: no-store`, and a startup warning whenever enabled outside development profiles (`dev`, `development`, `local`, `test`).
- **Rich inspection without custom annotations:** Reads standard Spring MVC mappings, `@PathVariable`, `@RequestParam`, `@RequestHeader`, `@CookieValue`, `@RequestPart`, `@RequestBody`, `MultipartFile`, `javax.validation` / `jakarta.validation` constraints, Jackson `@JsonProperty` / `@JsonIgnore`, and Spring Security / JSR-250 annotations automatically.

---

## Modules

| Module | Artifact (`io.github.itech-mm.apiro`) | Purpose | Bytecode |
| --- | --- | --- | --- |
| **Spec** | `apiro-spec` | Manifest v1 model, validator, and canonical JSON examples (zero dependencies) | Java 8 |
| **Spring WebMVC** | `apiro-spring-webmvc` | Runtime Spring MVC detector, `@EnableApiro`, `ManifestBuilder`, `/apiro/manifest` controller | Java 8 |
| **Spring Boot Starter** | `apiro-spring-boot-starter` | Spring Boot auto-configuration gated on `apiro.enabled=true` | Java 8 |

---

## Quick Start (Spring Boot)

### 1. Add the dependency

**Maven (`pom.xml`):**

```xml
<dependency>
    <groupId>io.github.itech-mm.apiro</groupId>
    <artifactId>apiro-spring-boot-starter</artifactId>
    <version>1.0.1</version>
</dependency>
```

**Gradle (Kotlin DSL — `build.gradle.kts`):**

```kotlin
implementation("io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1")
```

**Gradle (Groovy DSL — `build.gradle`):**

```groovy
implementation 'io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1'
```

### 2. Enable in your development profile

Keep Apiro disabled in production and enable it only in `application-dev.yml` (or `application-local.properties`):

```yaml
apiro:
  enabled: true
  # Optional: fix a dev token instead of generating a random one on every restart
  token: dev-apiro-token
  # Optional: advertise auth schemes on restricted endpoints (bearer, basic, apiKey)
  security:
    authentication:
      - bearer
```

### 3. Start your application and verify

On startup, Apiro logs the endpoint URL and token (if auto-generated):

```text
INFO ApiroStartup : Apiro manifest endpoint is enabled at /apiro/manifest
INFO ApiroStartup : Apiro manifest token is taken from apiro.token
```

Test it with `curl`:

```bash
curl -H "X-Apiro-Token: dev-apiro-token" http://localhost:8080/apiro/manifest
```

### 4. Import into Apiro Desktop or CLI

- **Apiro Desktop:** `File → New Project` (or `Project Settings → Manifest Source`) → enter `http://localhost:8080/apiro/manifest` and your `X-Apiro-Token`.
- **Apiro CLI:**

```bash
apiro import orders --from http://localhost:8080/apiro/manifest --token dev-apiro-token
```

---

## Quick Start (Plain Spring MVC)

If you are not using Spring Boot, depend on `apiro-spring-webmvc` and add `@EnableApiro` to a `@Configuration` class:

```xml
<dependency>
    <groupId>io.github.itech-mm.apiro</groupId>
    <artifactId>apiro-spring-webmvc</artifactId>
    <version>1.0.1</version>
</dependency>
```

```java
import io.github.itech_mm.apiro.spring.webmvc.EnableApiro;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

@Configuration
@EnableWebMvc
@EnableApiro
public class WebConfig {
}
```

See [docs/spring-integration.md](docs/spring-integration.md) for Spring Security rules, custom `ManifestBuilder` usage, and Servlet context configuration.

---

## Configuration Properties

| Property | Type | Default | Description |
| --- | --- | --- | --- |
| `apiro.enabled` | `boolean` | `false` | Enables auto-configuration and exposes `GET /apiro/manifest` (Spring Boot starter). |
| `apiro.token` | `string` | *(random)* | Expected `X-Apiro-Token` header value. When unset, a random Base64URL token is generated and logged once at startup. |
| `apiro.context-path` | `string` | `server.servlet.context-path` | Application context path written to the manifest (`server.context-path` is also checked as fallback). |
| `apiro.servlet-path` | `string` | `spring.mvc.servlet.path` | Dispatcher servlet path written to the manifest. |
| `apiro.exclude-packages` | `list<string>` | `[]` | Package prefixes whose controllers are excluded from the manifest (comma-separated or YAML list). |
| `apiro.security.authentication` | `list<string>` | `[]` | Authentication schemes (e.g. `bearer`, `basic`, `apiKey`) attached to restricted endpoints. |
| `apiro.export-file` | `string` | *(none)* | Optional file path where the manifest JSON is written at startup (with `0600` permissions on POSIX systems). |

> **Tip:** Compile your application with `-parameters` (enabled by default in Spring Boot's Maven/Gradle plugins) so parameter names without explicit `@RequestParam("name")` attributes are preserved in the manifest.

---

## Documentation

- **[Configuration & Security Guide](docs/configuration.md)** — Full property reference, token handling, Spring Security `SecurityFilterChain` examples, profile warnings, and file export.
- **[Spring Integration Guide](docs/spring-integration.md)** — Spring Boot starter vs. plain Spring MVC (`@EnableApiro`), package exclusions, and programmatic `ManifestBuilder` usage.
- **[Manifest v1 Specification](docs/manifest-format.md)** — JSON structure (`manifestVersion: 1`), parameter & body mapping, Bean Validation constraints, Jackson annotations, security detection, and canonical examples.
- **[Build an Apiro SDK for Your Language](docs/building-an-sdk.md)** — Open guide for global developers who want to build community SDKs (Python/Django/FastAPI, C#/.NET, Go, Node.js, etc.): just follow the `X-Apiro-Token` endpoint and Manifest v1 JSON pattern—build the rest your way.

---

## Compatibility Matrix

Verified on every commit in [GitHub Actions](.github/workflows/build.yml):

| Integration | Tested Versions | JDK |
| --- | --- | --- |
| **Spring Boot (`apiro-spring-boot-starter`)** | `2.7.18` | JDK 8, JDK 17 |
| **Spring Boot (`apiro-spring-boot-starter`)** | `3.2.12`, `3.5.16`, `4.0.7`, `4.1.2` | JDK 17 |
| **Plain Spring MVC (`apiro-spring-webmvc`)** | `5.3.39`, `6.2.0`, `7.0.0` | JDK 17 |
| **Core Model (`apiro-spec`)** | Zero dependencies | JDK 8+ |

---

## Building from Source

Requires **JDK 17 or later** (produces Java 8 bytecode via `--release 8`):

```bash
# Build and run all unit & integration tests
mvn verify

# Test against a specific Spring Framework version
mvn verify -pl apiro-spring-webmvc -am -Dspring.framework.version=6.2.0

# Test the Spring Boot starter against a specific Boot baseline
mvn install -DskipTests -pl apiro-spring-webmvc -am
mvn verify -pl apiro-spring-boot-starter -Dspring.boot.baseline=3.5.16
```

---

## License

Copyright 2026 **Flexitech MM**. Licensed under the [Apache License 2.0](LICENSE).
