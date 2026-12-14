# Configuration and security guide

You configure Apiro SDK with standard Spring `Environment` properties (`application.yml`, `application.properties`, environment variables or `@PropertySource`).

---

## Property reference

### `apiro.enabled`
- Type: `boolean`
- Default: `false`
- Applies to: `apiro-spring-boot-starter`

Controls whether `ApiroAutoConfiguration` activates. When it's `false` or missing, no Apiro beans or HTTP routes are registered.

### `apiro.token`
- Type: `string`
- Default: a random token (32 random bytes, Base64URL-encoded without padding)

Clients must send this value in the `X-Apiro-Token` header when calling `GET /apiro/manifest`. The token is compared in constant time with `MessageDigest.isEqual(...)`. A missing or wrong token gets `401 Unauthorized` with `Cache-Control: no-store`.

If `apiro.token` is unset, Apiro logs the generated token once at startup:

```text
INFO ApiroStartup : Apiro manifest token (generated, apiro.token is not set): <token>
```

### `apiro.context-path`
- Type: `string`
- Fallback order: `apiro.context-path`, `server.servlet.context-path`, `server.context-path`

The value is normalized to have a leading `/` and no trailing `/` (a trailing `/*` is also stripped). It's written to `application.contextPath` in the manifest.

### `apiro.servlet-path`
- Type: `string`
- Fallback order: `apiro.servlet-path`, `spring.mvc.servlet.path`

Normalized the same way as `apiro.context-path` and written to `application.servletPath`.

### `apiro.exclude-packages`
- Type: `List<String>` (comma-separated string or indexed YAML list)
- Default: `[]`

Leaves out controllers whose class name starts with any of these package prefixes. A trailing `.` or `*` (as in `com.example.internal.*`) is trimmed. `ApiroManifestController` and Spring Boot's `BasicErrorController` are always excluded.

### `apiro.security.authentication`
- Type: `List<String>` (comma-separated string or indexed YAML list)
- Default: `[]`
- Common values: `bearer`, `basic`, `apiKey`

These schemes are attached only to endpoints detected as `restricted`, for example ones annotated with `@PreAuthorize`, `@Secured`, `@RolesAllowed` or `@DenyAll`. Open endpoints (`permitAll`) don't get them.

### `apiro.export-file`
- Type: `string`
- Default: *(unset)*

When set, `ApiroStartup` builds the manifest once after `ContextRefreshedEvent` and writes it as UTF-8 JSON to this path, creating parent directories if needed. On POSIX filesystems the file is restricted to `rw-------` (`0600`).

This is useful in CI pipelines, or for importing without a running server (`apiro import orders --from target/apiro/manifest.json`).

### Application name (`spring.application.name`)
`ApiroSettings` reads `spring.application.name` and, if it isn't blank, writes it to `application.name` in the manifest.

---

## Complete YAML example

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

The same settings as `.properties`:

```properties
apiro.enabled=true
apiro.token=${APIRO_TOKEN:dev-local-token}
apiro.exclude-packages=com.example.internal,org.springdoc
apiro.security.authentication=bearer
apiro.export-file=target/apiro/manifest.json
```

---

## Production safety

1. Never set `apiro.enabled=true` in your default `application.yml`. Put it only in a development profile such as `application-dev.yml` or `application-local.yml`.
2. If Spring profiles are active and none of them is `dev`, `development`, `local` or `test`, `ApiroStartup` logs a `WARN`:
   ```text
   WARN ApiroStartup : Apiro manifest endpoint is enabled while profiles [prod] are active. It exposes the route surface of this application.
   ```
3. `GET /apiro/manifest` always responds with `Cache-Control: no-store`.

---

## Working with Spring Security

`ApiroManifestController` checks `X-Apiro-Token` itself. If your application uses Spring Security and requires authentication on all routes, permit `/apiro/manifest` in your dev security configuration so Apiro Desktop and CLI can reach it with just the token:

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

> On Spring Boot 2.7 / Spring Security 5.x, use `.antMatchers("/apiro/manifest").permitAll()`.

---

## Parameter names (`-parameters`)

If a controller uses `@RequestParam` or `@PathVariable` without a name (such as `@RequestParam int page`), the bytecode has to include method parameter names, which you get with `javac -parameters`. Without them, Apiro logs a warning (`parameter N has no name, compile with -parameters`) and skips that parameter.

The Spring Boot Maven and Gradle parent enables `-parameters` for you. With plain Maven, set it on `maven-compiler-plugin`:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <parameters>true</parameters>
    </configuration>
</plugin>
```
