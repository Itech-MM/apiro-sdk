# Configuration & Security Guide

Apiro SDK is configured through standard Spring `Environment` properties (`application.yml`, `application.properties`, environment variables, or `@PropertySource`).

---

## Property Reference

### `apiro.enabled`
- **Type:** `boolean`
- **Default:** `false`
- **Applies to:** `apiro-spring-boot-starter`
- Controls whether `ApiroAutoConfiguration` activates. When `false` or omitted, no Apiro beans or HTTP routes are registered.

### `apiro.token`
- **Type:** `string`
- **Default:** Auto-generated random token (32 random bytes, Base64URL-encoded without padding)
- Clients must send this value in the `X-Apiro-Token` request header when calling `GET /apiro/manifest`.
- Token comparison uses constant-time `MessageDigest.isEqual(...)`. Missing or invalid tokens return `401 Unauthorized` with `Cache-Control: no-store`.
- If `apiro.token` is unset, Apiro logs the generated token **once** at startup:
  ```text
  INFO ApiroStartup : Apiro manifest token (generated, apiro.token is not set): <token>
  ```

### `apiro.context-path`
- **Type:** `string`
- **Fallback order:** `apiro.context-path` → `server.servlet.context-path` → `server.context-path`
- Normalized with a leading `/` and no trailing `/` (trailing `/*` is also stripped). Written to `application.contextPath` in the manifest.

### `apiro.servlet-path`
- **Type:** `string`
- **Fallback order:** `apiro.servlet-path` → `spring.mvc.servlet.path`
- Normalized the same way as `apiro.context-path` and written to `application.servletPath`.

### `apiro.exclude-packages`
- **Type:** `List<String>` (comma-separated string or indexed YAML list)
- **Default:** `[]`
- Excludes controllers whose class name starts with any configured package prefix. Trailing `.` or `*` wildcards (for example `com.example.internal.*`) are trimmed automatically.
- `ApiroManifestController` and Spring Boot's `BasicErrorController` are always excluded automatically.

### `apiro.security.authentication`
- **Type:** `List<String>` (comma-separated string or indexed YAML list)
- **Default:** `[]`
- Common values: `bearer`, `basic`, `apiKey`.
- Attached **only** to endpoints whose detected authorization access level is `restricted` (for example annotated with `@PreAuthorize`, `@Secured`, `@RolesAllowed`, or `@DenyAll`). Open endpoints (`permitAll`) do not receive authentication schemes.

### `apiro.export-file`
- **Type:** `string`
- **Default:** *(unset)*
- When set, `ApiroStartup` builds the manifest once after `ContextRefreshedEvent` and writes the UTF-8 JSON to the specified file path (creating parent directories automatically).
- On POSIX filesystems, the exported file is restricted to `rw-------` (`0600`).
- Useful for CI pipelines or offline import (`apiro import orders --from target/apiro/manifest.json`) without running a live server.

### Application Name (`spring.application.name`)
- `ApiroSettings` automatically reads `spring.application.name` and writes it to `application.name` in the manifest when non-blank.

---

## Complete YAML Example

```yaml
# src/main/resources/application-dev.yml
spring:
  application:
    name: orders-service

apiro:
  enabled: true
  token: ${APIRO_TOKEN:dev-local-token}
  exclude-packages:
    - com.example.internal
    - org.springdoc
  security:
    authentication:
      - bearer
  export-file: target/apiro/manifest.json
```

Equivalent `.properties` format:

```properties
apiro.enabled=true
apiro.token=${APIRO_TOKEN:dev-local-token}
apiro.exclude-packages=com.example.internal,org.springdoc
apiro.security.authentication=bearer
apiro.export-file=target/apiro/manifest.json
```

---

## Production Safety Guardrails

1. **Opt-in by default:** Never set `apiro.enabled=true` in your default `application.yml`. Put it exclusively in a development profile such as `application-dev.yml` or `application-local.yml`.
2. **Non-development profile warning:** If active Spring profiles are set and none of them is in `{dev, development, local, test}`, `ApiroStartup` logs a `WARN`:
   ```text
   WARN ApiroStartup : Apiro manifest endpoint is enabled while profiles [prod] are active. It exposes the route surface of this application.
   ```
3. **No HTTP caching:** `GET /apiro/manifest` always responds with `Cache-Control: no-store`.

---

## Working with Spring Security

`GET /apiro/manifest` performs its own `X-Apiro-Token` verification inside `ApiroManifestController`. If your application uses Spring Security and requires authentication on all routes by default, permit `/apiro/manifest` in your dev security configuration so Apiro Desktop/CLI can reach it with `X-Apiro-Token` alone:

```java
@Bean
SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    return http
            .authorizeHttpRequests(auth -> auth
                    .requestMatchers("/apiro/manifest").permitAll()
                    .anyRequest().authenticated()
            )
            .build();
}
```

> **Note:** On Spring Boot 2.7 / Spring Security 5.x, use `.antMatchers("/apiro/manifest").permitAll()`.

---

## Parameter Name Discovery (`-parameters`)

If a controller uses `@RequestParam` or `@PathVariable` without an explicit name attribute (for example `@RequestParam int page`), Java bytecode must include method parameter names via `javac -parameters`. Otherwise, Apiro logs a warning (`parameter N has no name, compile with -parameters`) and skips the unnamed parameter.

- **Spring Boot Maven/Gradle parent:** `-parameters` is enabled automatically.
- **Plain Maven (`maven-compiler-plugin`):**

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <parameters>true</parameters>
    </configuration>
</plugin>
```
