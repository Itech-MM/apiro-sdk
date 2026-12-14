# Manifest v1 Specification

Apiro SDK emits canonical JSON documents conforming to **`manifestVersion: 1`** (defined in `apiro-spec`). Endpoints and schema keys are sorted deterministically by Unicode code-point order so diffs between runs remain clean.

Complete example fixtures are bundled in [`apiro-spec/src/main/resources/examples/`](../apiro-spec/src/main/resources/examples/):
- `minimal.json` — Minimal valid manifest
- `orders.json` — Full CRUD service with nested DTOs, constraints, and security
- `conditions.json` — Mapping `params` / `headers` conditions
- `generics.json` — Generic wrapper DTOs (e.g. `ApiResponse<T>`)
- `methodless.json` — `@RequestMapping` without an explicit HTTP method
- `responses.json` — Per-endpoint `responses` and global `@ControllerAdvice` / `@ExceptionHandler` `errors`
- `security.json` — Class-level, method-level, and meta-annotation security rules

---

## Top-Level Structure

```json
{
  "manifestVersion": 1,
  "source": "runtime",
  "generator": {
    "name": "apiro-spring-webmvc",
    "version": "1.0.1",
    "framework": "spring-webmvc",
    "frameworkVersion": "6.2.0"
  },
  "generatedAt": "2026-12-14T10:15:30Z",
  "application": {
    "name": "orders-service",
    "contextPath": "/shop",
    "servletPath": "/api"
  },
  "endpoints": [ ... ],
  "errors": [ ... ],
  "schemas": { ... }
}
```

| Field | Description |
| --- | --- |
| `manifestVersion` | Integer schema version (currently `1`, `ManifestVersion.CURRENT`). |
| `source` | `"runtime"` when produced by `apiro-spring-webmvc`. |
| `generator` | Generator artifact name, version, framework (`spring-webmvc`), and detected Spring version. |
| `generatedAt` | UTC ISO-8601 timestamp truncated to seconds. |
| `application` | Optional application metadata (`name`, `contextPath`, `servletPath`). |
| `endpoints` | Sorted list of detected HTTP endpoints. |
| `errors` | Optional list of global error responses (`exception`, `status`, `contentType`, `schema`, `handler`) detected from `@ControllerAdvice` / `@ExceptionHandler` methods. |
| `schemas` | Map of named object schemas referenced via `{"ref": "<schemaKey>"}`. |

---

## Endpoint Fields

Each controller handler method (expanded per HTTP method and URL pattern) produces an `Endpoint`:

| Field | Description |
| --- | --- |
| `id` | Stable unique identifier, e.g. `POST /orders/{customerId}#com.shop.OrderController.create(long,com.shop.CreateOrder)`. |
| `method` | HTTP verb (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), or `"ANY"` (`Endpoint.ANY_METHOD`) for methodless `@RequestMapping` handlers. |
| `path` | Normalized path template (e.g. `/orders/{customerId}`). Regex suffixes in Spring templates (`{id:[0-9]+}`) are extracted onto the path parameter's `schema.pattern`, and the original template is preserved in `pattern`. |
| `group` | Controller simple class name (used as folder name in Apiro Desktop). |
| `name` | Handler method name. |
| `deprecated` | `true` when the handler method or controller class is annotated with `@Deprecated`. |
| `consumes` / `produces` | Declared media types from the mapping annotations. |
| `conditions` | Mapping `params` / `headers` conditions when declared on `@RequestMapping`. |
| `parameters` | Detected `path`, `query`, `header`, `cookie`, and `part` parameters. |
| `body` | Detected `@RequestBody` payload (`contentType`, `required`, `schema`). |
| `responses` | Optional list of declared HTTP responses (`status` 100–599, `contentType`, `schema`) inferred from return types and `@ResponseStatus`. |
| `security` | Detected authorization and configured authentication metadata (when declared). |
| `handler` | Reflection metadata (`className`, `methodName`, `parameterTypes`). |

---

## Parameter & Body Mapping

`ParameterReader` inspects Spring MVC handler parameters in this order:

| Spring Annotation / Type | Manifest Location (`in`) | Notes |
| --- | --- | --- |
| `@PathVariable` | `path` | Always `required: true`; template regex copied to `schema.pattern`. Undeclared path template variables are synthesized as `string`. |
| `@RequestParam` | `query` (or `part` for file types) | Respects `required`, `defaultValue`, and `Optional<T>`. |
| `@RequestHeader` | `header` | `HttpHeaders` map parameters are skipped; single header parameters are recorded. |
| `@CookieValue` | `cookie` | Respects `required`, `defaultValue`, and `Optional<T>`. |
| `@RequestPart` | `part` | Multipart fields and uploads. |
| `@RequestBody` | `body` | Maps full DTO / generic schema into `schemas` with `$ref`-style `{"ref": "..."}`. |
| Unannotated `MultipartFile` | `part` | Automatically detected as a multipart upload parameter. |
| Unannotated simple scalar | `query` | Recorded as optional query parameter when parameter name is available. |
| `@ModelAttribute` | *(warning logged)* | Not expanded yet; emits a non-fatal build warning. |

---

## Schema Mapping & Bean Validation

`SchemaMapper` resolves Java types, records, POJOs, enums, collections, arrays, `Optional<T>`, and parameterized generic wrappers (such as `ApiResponse<Order>`) up to `MAX_DEPTH = 5` and `MAX_CONTAINERS = 10`:

- **Jackson support (reflection-based, zero hard dependency):**
  - `@JsonProperty("custom_name")` renames the schema property.
  - `@JsonIgnore` omits the field from the schema.
- **Opaque types:** Framework/JDK internals (`java.*`, `javax.*`, `jakarta.*`, `org.springframework.*`, `com.fasterxml.jackson.*`, `tools.jackson.*`) not matched as known scalar/date/UUID types map to `{"type": "any"}` (and `Map` maps to `{"type": "object"}`).
- **Bean Validation (`javax.validation.constraints.*` and `jakarta.validation.constraints.*`):**

| Validation Annotation | Schema Effect |
| --- | --- |
| `@NotNull` | Marks property/parameter as `required` |
| `@NotBlank` | Marks as `required` + `minLength: 1` (for strings) |
| `@NotEmpty` | Marks as `required` + `minLength: 1` (strings) or `minItems: 1` (arrays) |
| `@Size(min, max)` | Sets `minLength` / `maxLength` (strings) or `minItems` / `maxItems` (arrays) |
| `@Min` / `@DecimalMin` (inclusive) | Sets `minimum` (numeric/integer types) |
| `@Max` / `@DecimalMax` (inclusive) | Sets `maximum` (numeric/integer types) |
| `@Positive` / `@PositiveOrZero` | Sets `minimum: 1` / `minimum: 0` (integers) |
| `@Pattern(regexp = ...)` | Sets `pattern` (strings) |
| `@Email` | Sets `format: "email"` (strings) |

*(Annotations scoped to specific validation `groups` are skipped so conditional group rules do not falsely restrict default payloads.)*

---

## Security Detection

`SecurityReader` inspects annotations on the handler method first, then walks the controller class hierarchy (including one level of meta-annotations):

| Annotation | Detected `authorization.access` |
| --- | --- |
| `@PreAuthorize("permitAll")` / `@PreAuthorize("permitAll()")` | `open` |
| Any other `@PreAuthorize(...)` | `restricted` |
| `@Secured(...)` | `restricted` |
| `@RolesAllowed(...)` (`javax` or `jakarta`) | `restricted` |
| `@DenyAll` (`javax` or `jakarta`) | `restricted` |
| `@PermitAll` (`javax` or `jakarta`) | `open` |

When an endpoint resolves to `restricted` **and** `apiro.security.authentication` is configured (e.g. `bearer`), Apiro adds:

```json
"security": {
  "authentication": {
    "status": "declared",
    "schemes": ["bearer"],
    "source": "configuration"
  },
  "authorization": {
    "status": "declared",
    "access": "restricted",
    "source": "method-annotation"
  }
}
```
