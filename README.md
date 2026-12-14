# Apiro SDK

[![Maven Central](https://img.shields.io/maven-central/v/io.github.itech-mm.apiro/apiro-spring-boot-starter?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.itech-mm.apiro/apiro-spring-boot-starter)
[![Build](https://github.com/Itech-MM/apiro-sdk/actions/workflows/build.yml/badge.svg)](https://github.com/Itech-MM/apiro-sdk/actions/workflows/build.yml)
[![Java](https://img.shields.io/badge/Java-8%2B-orange)](#compatibility-matrix)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)

Apiro SDK reads your Spring MVC or Spring Boot controllers at runtime and serves a list of their endpoints, called the manifest, at `GET /apiro/manifest`. It can also write the manifest to a file. [Apiro Desktop and CLI](https://github.com/flexitech-mm/apiro) import it to sync your routes, parameters, request schemas, validation rules and security metadata, so you don't have to maintain a separate spec file. The endpoint is protected by a token, and the output is deterministic.

> [!TIP]
> ### 👋 Welcome, developers
> We'd love your help making the Apiro SDK better, especially by bringing it to more languages. If you work with Python, .NET, Go, Node.js, PHP, Ruby, Rust or anything else, start with the **[SDK development guide](docs/building-an-sdk.md)**. An early prototype is welcome too.

---

## Why Apiro SDK?

- `apiro-spec` has no dependencies. `apiro-spring-webmvc` and `apiro-spring-boot-starter` don't pull in Jackson, Gson, the Servlet API (`javax.servlet` / `jakarta.servlet`) or JavaFX, and CI enforces this with `maven-enforcer-plugin`.
- The same artifact works across Spring generations. It's compiled to Java 8 bytecode and tested in CI on Spring Boot 2.7 to 4.1 and Spring Framework 4.0 to 7.0 (tested in CI on 4.3 through 7.0).
- It's off unless you set `apiro.enabled=true`. Requests need an `X-Apiro-Token` header, which is checked in constant time, and a random token is generated if you don't set one. Responses are sent with `Cache-Control: no-store`, and you get a startup warning if it's enabled outside a development profile (`dev`, `development`, `local`, `test`).
- You don't need custom annotations. It reads standard Spring MVC mappings, `@PathVariable`, `@RequestParam`, `@RequestHeader`, `@CookieValue`, `@RequestPart`, `@RequestBody`, `MultipartFile`, `javax.validation` / `jakarta.validation` constraints, Jackson `@JsonProperty` / `@JsonIgnore`, and Spring Security / JSR-250 annotations.

---

## Modules

| Module | Artifact (`io.github.itech-mm.apiro`) | Purpose | Bytecode |
| --- | --- | --- | --- |
| Spec | `apiro-spec` | Manifest v1 model, validator and canonical JSON examples (no dependencies) | Java 8 |
| Spring WebMVC | `apiro-spring-webmvc` | Runtime Spring MVC detector, `@EnableApiro`, `ManifestBuilder`, `/apiro/manifest` controller | Java 8 |
| Spring Boot Starter | `apiro-spring-boot-starter` | Spring Boot auto-configuration, active when `apiro.enabled=true` | Java 8 |

---

## Quick start (Spring Boot)

### 1. Add the dependency

Maven (`pom.xml`):

```xml
<dependency>
    <groupId>io.github.itech-mm.apiro</groupId>
    <artifactId>apiro-spring-boot-starter</artifactId>
    <version>1.0.1</version>
</dependency>
```

Gradle Kotlin DSL (`build.gradle.kts`):

```kotlin
implementation("io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1")
```

Gradle Groovy DSL (`build.gradle`):

```groovy
implementation 'io.github.itech-mm.apiro:apiro-spring-boot-starter:1.0.1'
```

### 2. Enable it in your development profile

Leave Apiro disabled in production. Enable it only in `application-dev.yml` (or `application-local.properties`):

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

### 3. Start your application and check it

At startup, Apiro logs the endpoint URL, and the token if it generated one:

```text
INFO ApiroStartup : Apiro manifest endpoint is enabled at /apiro/manifest
INFO ApiroStartup : Apiro manifest token is taken from apiro.token
```

Test it with `curl`:

```bash
curl -H "X-Apiro-Token: dev-apiro-token" http://localhost:8080/apiro/manifest
```

### 4. Import into Apiro Desktop or CLI

In Apiro Desktop, go to `File → New Project` (or `Project Settings → Manifest Source`), then enter `http://localhost:8080/apiro/manifest` and your `X-Apiro-Token`.

With the Apiro CLI:

```bash
apiro import orders --from http://localhost:8080/apiro/manifest --token dev-apiro-token
```

---

## Quick start (plain Spring MVC)

Without Spring Boot, depend on `apiro-spring-webmvc` and add `@EnableApiro` to a `@Configuration` class:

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

[docs/spring-integration.md](docs/spring-integration.md) covers Spring Security rules, custom `ManifestBuilder` usage and Servlet context configuration.

---

## Configuration properties

| Property | Type | Default | Description |
| --- | --- | --- | --- |
| `apiro.enabled` | `boolean` | `false` | Turns on auto-configuration and exposes `GET /apiro/manifest` (Spring Boot starter). |
| `apiro.token` | `string` | *(random)* | Value expected in the `X-Apiro-Token` header. If unset, a random Base64URL token is generated and logged once at startup. |
| `apiro.context-path` | `string` | `server.servlet.context-path` | Application context path written to the manifest (`server.context-path` is the fallback). |
| `apiro.servlet-path` | `string` | `spring.mvc.servlet.path` | Dispatcher servlet path written to the manifest. |
| `apiro.exclude-packages` | `list<string>` | `[]` | Controllers under these package prefixes are left out of the manifest (comma-separated or YAML list). |
| `apiro.security.authentication` | `list<string>` | `[]` | Authentication schemes (such as `bearer`, `basic`, `apiKey`) attached to restricted endpoints. |
| `apiro.export-file` | `string` | *(none)* | If set, the manifest JSON is written to this file at startup (with `0600` permissions on POSIX systems). |

> Compile your application with `-parameters` so that parameter names are kept in the manifest when you don't write `@RequestParam("name")`. Spring Boot's Maven and Gradle plugins enable it by default.

---

## Documentation

- [Configuration and security guide](docs/configuration.md): all properties, token handling, Spring Security `SecurityFilterChain` examples, profile warnings and file export.
- [Spring integration guide](docs/spring-integration.md): Spring Boot starter or plain Spring MVC (`@EnableApiro`), package exclusions, and using `ManifestBuilder` in code.
- [Manifest v1 specification](docs/manifest-format.md): JSON structure (`manifestVersion: 1`), parameter and body mapping, Bean Validation constraints, Jackson annotations, security detection and examples.
- [Build an Apiro SDK for your language](docs/building-an-sdk.md): for anyone who wants to write a community SDK (Python/Django/FastAPI, C#/.NET, Go, Node.js and so on). Follow the `X-Apiro-Token` endpoint and the Manifest v1 JSON, and build the rest your way.

---

## Compatibility matrix

Every commit is tested in [GitHub Actions](.github/workflows/build.yml):

| Integration | Tested versions | JDK |
| --- | --- | --- |
| Spring Boot (`apiro-spring-boot-starter`) | `2.7.18` | JDK 8, JDK 17 |
| Spring Boot (`apiro-spring-boot-starter`) | `3.2.12`, `3.5.16`, `4.0.7`, `4.1.2` | JDK 17 |
| Plain Spring MVC (`apiro-spring-webmvc`) | `4.3.30.RELEASE` | JDK 8 |
| Plain Spring MVC (`apiro-spring-webmvc`) | `5.3.39`, `6.2.0`, `7.0.0` | JDK 17 |
| Core model (`apiro-spec`) | No dependencies | JDK 8+ |

---

## Building from source

You need JDK 17 or later. The build produces Java 8 bytecode with `--release 8`.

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

Copyright 2026 Flexitech MM. Licensed under the [Apache License 2.0](LICENSE).
