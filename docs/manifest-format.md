# Manifest v1 specification

Apiro SDK writes JSON documents that follow `manifestVersion: 1`, defined in `apiro-spec`. Endpoints and schema keys are sorted by Unicode code point, so diffs between runs stay clean.

Example files are in [`apiro-spec/src/main/resources/examples/`](../apiro-spec/src/main/resources/examples/):

- `minimal.json`: the smallest valid manifest
- `orders.json`: a full CRUD service with nested DTOs, constraints and security
- `conditions.json`: mapping `params` and `headers` conditions
- `generics.json`: generic wrapper DTOs (such as `ApiResponse<T>`)
- `methodless.json`: `@RequestMapping` without an explicit HTTP method
- `responses.json`: `responses` for each endpoint and global `errors` from `@ControllerAdvice` / `@ExceptionHandler`
- `security.json`: security rules from classes, methods and meta-annotations

---

## Top-level structure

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
| `generator` | Generator artifact name, version, framework (`spring-webmvc`) and detected Spring version. |
| `generatedAt` | UTC ISO-8601 timestamp, truncated to seconds. |
| `application` | Optional application metadata (`name`, `contextPath`, `servletPath`). |
| `endpoints` | Sorted list of detected HTTP endpoints. |
| `errors` | Optional list of global error responses (`exception`, `status`, `contentType`, `schema`, `handler`), detected from `@ControllerAdvice` / `@ExceptionHandler` methods. |
| `schemas` | Map of named object schemas, referenced with `{"ref": "<schemaKey>"}`. |

---

## Endpoint fields

Each controller handler method produces an `Endpoint` for every HTTP method and URL pattern it maps.

| Field | Description |
| --- | --- |
| `id` | Stable unique identifier, such as `POST /orders/{customerId}#com.shop.OrderController.create(long,com.shop.CreateOrder)`. |
| `method` | HTTP verb (`GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `HEAD`, `OPTIONS`), or `"ANY"` (`Endpoint.ANY_METHOD`) for `@RequestMapping` handlers with no method. |
| `path` | Normalized path template (such as `/orders/{customerId}`). Regex suffixes in Spring templates (`{id:[0-9]+}`) are moved to the path parameter's `schema.pattern`, and the original template is kept in `pattern`. |
| `group` | Simple class name of the controller (used as the folder name in Apiro Desktop). |
| `name` | Handler method name. |
| `deprecated` | `true` when the handler method or controller class has `@Deprecated`. |
| `consumes` / `produces` | Media types declared on the mapping annotations. |
| `conditions` | Mapping `params` and `headers` conditions declared on `@RequestMapping`. |
| `parameters` | Detected `path`, `query`, `header`, `cookie` and `part` parameters. |
| `body` | Detected `@RequestBody` payload (`contentType`, `required`, `schema`). |
| `responses` | Optional list of declared HTTP responses (`status` 100–599, `contentType`, `schema`) inferred from return types and `@ResponseStatus`. |
| `security` | Detected authorization and configured authentication metadata (when declared). |
| `handler` | Reflection metadata (`className`, `methodName`, `parameterTypes`). |

---

## Parameter and body mapping

`ParameterReader` checks Spring MVC handler parameters in this order:

| Spring annotation / type | Manifest location (`in`) | Notes |
| --- | --- | --- |
| `@PathVariable` | `path` | Always `required: true`. The template regex is copied to `schema.pattern`. Path template variables with no matching parameter are added as `string`. |
| `@RequestParam` | `query` (or `part` for file types) | Respects `required`, `defaultValue` and `Optional<T>`. |
| `@RequestHeader` | `header` | `HttpHeaders` map parameters are skipped. Single header parameters are recorded. |
| `@CookieValue` | `cookie` | Respects `required`, `defaultValue` and `Optional<T>`. |
| `@RequestPart` | `part` | Multipart fields and uploads. |
| `@RequestBody` | `body` | Maps the full DTO or generic schema into `schemas` with a `$ref`-style `{"ref": "..."}`. |
| Unannotated `MultipartFile` | `part` | Treated as a multipart upload parameter. |
| Unannotated simple scalar | `query` | Recorded as an optional query parameter if the parameter name is available. |
| `@ModelAttribute` | *(warning logged)* | Not expanded yet. Emits a non-fatal build warning. |

---

## Schema mapping and Bean Validation

`SchemaMapper` handles Java types, records, POJOs, enums, collections, arrays, `Optional<T>` and parameterized generic wrappers (such as `ApiResponse<Order>`), up to `MAX_DEPTH = 5` and `MAX_CONTAINERS = 10`.

Jackson annotations are read by reflection, so Jackson isn't a dependency. `@JsonProperty("custom_name")` renames the schema property, and `@JsonIgnore` leaves the field out.

JDK and framework internals (`java.*`, `javax.*`, `jakarta.*`, `org.springframework.*`, `com.fasterxml.jackson.*`, `tools.jackson.*`) that aren't a known scalar, date or UUID type map to `{"type": "any"}`. `Map` maps to `{"type": "object"}`.

Bean Validation constraints from both `javax.validation.constraints.*` and `jakarta.validation.constraints.*` are applied like this:

| Validation annotation | Schema effect |
| --- | --- |
| `@NotNull` | Marks the property or parameter as `required` |
| `@NotBlank` | Marks as `required` and sets `minLength: 1` (strings) |
| `@NotEmpty` | Marks as `required` and sets `minLength: 1` (strings) or `minItems: 1` (arrays) |
| `@Size(min, max)` | Sets `minLength` / `maxLength` (strings) or `minItems` / `maxItems` (arrays) |
| `@Min` / `@DecimalMin` (inclusive) | Sets `minimum` (numeric and integer types) |
| `@Max` / `@DecimalMax` (inclusive) | Sets `maximum` (numeric and integer types) |
| `@Positive` / `@PositiveOrZero` | Sets `minimum: 1` / `minimum: 0` (integers) |
| `@Pattern(regexp = ...)` | Sets `pattern` (strings) |
| `@Email` | Sets `format: "email"` (strings) |

Annotations limited to specific validation `groups` are skipped, so that group rules don't wrongly restrict the default payload.

---

## Security detection

`SecurityReader` checks the handler method's annotations first, then walks up the controller class hierarchy, including one level of meta-annotations.

| Annotation | Detected `authorization.access` |
| --- | --- |
| `@PreAuthorize("permitAll")` / `@PreAuthorize("permitAll()")` | `open` |
| Any other `@PreAuthorize(...)` | `restricted` |
| `@Secured(...)` | `restricted` |
| `@RolesAllowed(...)` (`javax` or `jakarta`) | `restricted` |
| `@DenyAll` (`javax` or `jakarta`) | `restricted` |
| `@PermitAll` (`javax` or `jakarta`) | `open` |

When an endpoint is `restricted` and `apiro.security.authentication` is set (for example to `bearer`), Apiro adds:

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
