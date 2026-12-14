# Build an Apiro SDK for your language

Do you want to use [Apiro Desktop and CLI](https://github.com/flexitech-mm/apiro) with Python (Django, FastAPI, Flask), C# / .NET, Go, Node.js / TypeScript, PHP (Laravel), Ruby (Rails) or Rust?

Community SDKs are welcome. Design your library however feels natural for your language and framework. The package name, architecture, config style, dependencies and license are your choice.

Apiro Desktop and CLI only care about two things:

1. How they fetch the manifest (`GET /apiro/manifest` with the `X-Apiro-Token` header, or a local JSON file).
2. The Manifest v1 JSON your SDK returns.

Everything else is up to you. You can start by listing routes and path parameters, then add request schemas, validation rules or auth detection later.

---

## 1. The minimal contract

Apiro Desktop and CLI can import JSON shaped like this:

```json
{
  "manifestVersion": 1,
  "source": "runtime",
  "generator": {
    "name": "apiro-django",
    "version": "0.1.0",
    "framework": "django",
    "frameworkVersion": "5.1"
  },
  "application": {
    "name": "orders-service"
  },
  "endpoints": [
    {
      "id": "POST /orders/{customerId}#orders.views.create_order",
      "method": "POST",
      "path": "/orders/{customerId}",
      "group": "orders",
      "name": "create_order",
      "consumes": ["application/json"],
      "produces": ["application/json"],
      "parameters": [
        {
          "name": "customerId",
          "in": "path",
          "required": true,
          "schema": { "type": "integer", "format": "int64" }
        },
        {
          "name": "dryRun",
          "in": "query",
          "defaultValue": "false",
          "schema": { "type": "boolean" }
        }
      ],
      "body": {
        "contentType": "application/json",
        "required": true,
        "schema": { "ref": "CreateOrder" }
      },
      "security": {
        "authentication": { "status": "declared", "schemes": ["bearer"], "source": "configuration" },
        "authorization": { "status": "declared", "access": "restricted", "source": "method-annotation" }
      }
    }
  ],
  "schemas": {
    "CreateOrder": {
      "type": "object",
      "title": "CreateOrder",
      "properties": {
        "sku": { "type": "string", "minLength": 1, "maxLength": 40 },
        "quantity": { "type": "integer", "minimum": 1 }
      },
      "required": ["sku", "quantity"]
    }
  }
}
```

There are more complete examples (minimal, nested DTOs, generics, conditions, security) in [`apiro-spec/src/main/resources/examples/`](../apiro-spec/src/main/resources/examples/).

---

## 2. Endpoint and token contract

This applies if your SDK serves a live HTTP endpoint, so that developers can connect from Apiro Desktop or run `apiro import <name> --from http://localhost:8000/apiro/manifest --token ...`.

| Item | Requirement |
| --- | --- |
| Route | `GET /apiro/manifest` (under the app's base or context path if it's mounted under one). |
| Auth header | `X-Apiro-Token`. Verify it with a constant-time comparison (`hmac.compare_digest` in Python, `CryptographicOperations.FixedTimeEquals` in C#, `subtle.ConstantTimeCompare` in Go, `crypto.timingSafeEqual` in Node.js). |
| Invalid or missing token | Return `401 Unauthorized` with `Cache-Control: no-store`. |
| Valid token | Return `200 OK`, `Content-Type: application/json; charset=utf-8` and `Cache-Control: no-store`. |
| Safe default | Keep the endpoint disabled by default so nobody exposes internal routes in production by accident. If it's enabled with no token configured, generate a random one and print it once at startup. |

> A static file works too. If your tool writes a `.json` file at build or startup time instead of serving HTTP, developers can import it with `apiro import <name> --from ./apiro-manifest.json` or File → Import in Apiro Desktop.

---

## 3. Manifest v1 JSON

### Top-level fields

| Field | Required? | Notes |
| --- | --- | --- |
| `manifestVersion` | Yes | Must be the integer `1`. |
| `generator` | Yes | Object with at least `"name"` (for example `"apiro-django"`). Optional: `version`, `framework`, `frameworkVersion`. |
| `endpoints` | Yes | Array of endpoints (use `[]` if there are none). |
| `source` | Optional | `"runtime"`, `"build"` or `"openapi"`. |
| `generatedAt` | Optional | UTC ISO-8601 timestamp (for example `"2026-12-14T10:15:30Z"`). |
| `application` | Optional | `{ "name", "contextPath", "servletPath" }` (omit if empty). |
| `errors` | Optional | Global error responses (`{ "exception", "status", "contentType", "schema", "handler" }`) from global exception handlers. |
| `schemas` | Optional | Map of reusable named object schemas, referenced with `{"ref": "<key>"}` (max 500 entries). |

### Endpoint fields

| Field | Required? | Notes |
| --- | --- | --- |
| `id` | Yes | Unique string per endpoint. Keep it the same across restarts so `apiro update` updates existing requests instead of creating duplicates. |
| `method` | Yes | `"GET"`, `"POST"`, `"PUT"`, `"PATCH"`, `"DELETE"`, `"HEAD"`, `"OPTIONS"` or `"ANY"`. |
| `path` | Yes | Must start with `/` and use `{paramName}` placeholders (for example, convert Django `<int:id>` or Gin/Express `:id` to `{id}`). |
| `pattern` | Optional | The framework's original pattern, if it differs from `path` (such as `/orders/<int:id>/`). |
| `group` | Optional | Folder name shown in Apiro Desktop (controller, blueprint, router or module name). |
| `name` | Optional | Handler, view or action function name. |
| `summary` | Optional | Short description or docstring summary. |
| `deprecated` | Optional | Set `true` only when deprecated (omit when `false`). |
| `consumes` / `produces` | Optional | Arrays of media types (such as `["application/json"]`). |
| `conditions` | Optional | `{ "params": [...], "headers": [...] }`, if the framework supports route conditions on headers or query values. |
| `parameters` | Optional | Array of `{ "name", "in", "required", "defaultValue", "description", "schema" }`. `in` can be `"path"`, `"query"`, `"header"`, `"cookie"`, `"form"` or `"part"`. Every `{var}` in `path` should have a matching `"in": "path"` entry with `"required": true`. |
| `body` | Optional | `{ "contentType", "required", "schema" }`. |
| `responses` | Optional | Declared endpoint responses (`[{ "status": 200, "contentType": "application/json", "schema": { ... } }]`, status `100`–`599`). |
| `security` | Optional | `{ "authentication": { "status": "declared", "schemes": ["bearer"], "source": "configuration" }, "authorization": { "status": "declared", "access": "restricted" | "open", "source": "method-annotation" | "class-annotation" } }`. |
| `handler` | Optional | `{ "className", "methodName", "parameterTypes": [...] }`. |

### Schema fields

`type` can be `"string"`, `"integer"`, `"number"`, `"boolean"`, `"array"`, `"object"`, `"file"` or `"any"`.

- To reference an entry in `schemas`, use `{"ref": "SchemaKey"}` on its own, with no sibling fields like `type` or `title`. `"SchemaKey"` must exist in the top-level `schemas`.
- Objects use `"type": "object"` and `"properties": { ... }`, with an optional `"required": ["fieldA"]`. Every required field should exist in `properties`.
- Arrays use `"type": "array"` and `"items": { ... }`.
- Enums use `"enumValues": ["OPEN", "CLOSED"]`. Note that the key is `enumValues`, not `enum`.
- All constraints are optional: `format` (such as `int32`, `int64`, `uuid`, `email`, `date-time`), `nullable`, `minimum`, `maximum`, `minLength`, `maxLength`, `pattern`, `minItems`, `maxItems`, `example`.

### Keeping the JSON clean

These are recommendations. They keep diffs small and avoid noisy updates when users re-import.

- Leave out unused fields instead of writing `null`, `false`, `""`, `[]` or `{}`. The one exception is the top-level `"endpoints": []`, which is always required.
- Sort `endpoints` by `(path, method, id)` and sort `schemas` keys alphabetically.
- Write integer limits such as `minLength` or `minimum` as `1`, not `1.0`.
- For circular DTO references, put named models in `schemas` and point to them with `{"ref": "..."}`. Cap the recursion depth, for example at 5 levels.
- Exclude `/apiro/manifest` so the manifest doesn't list itself.

---

## 4. Starting points by ecosystem

These are hints, not rules. Use whatever fits your framework.

### Python (Django / DRF / FastAPI / Flask)
- Django / DRF: walk `django.urls.get_resolver().url_patterns`. Convert `<int:id>`, `<uuid:pk>` and `<slug:slug>` to `{id}` with a matching `schema.type` and `format`. Read DRF `Serializer.get_fields()` for body schemas and `permission_classes` (`AllowAny` vs `IsAuthenticated`) for `security`.
- FastAPI: walk `app.routes` (`APIRoute`) and read Pydantic v2 `BaseModel.model_fields`.
- Token check: `hmac.compare_digest(expected.encode(), provided.encode())`.

### C# / .NET (ASP.NET Core)
- Inject `IApiDescriptionGroupCollectionProvider`, which supports both MVC controllers and Minimal APIs, and map `app.MapApiroManifest()`.
- Translate `{id:int}` and `{id:guid}` route constraints to `{id}` plus schema types.
- Read `[JsonPropertyName]`, `[JsonIgnore]`, `DataAnnotations` (`[Required]`, `[StringLength]`, `[Range]`, `[EmailAddress]`, `[RegularExpression]`), `[Authorize]` and `[AllowAnonymous]`.
- Token check: `CryptographicOperations.FixedTimeEquals(...)`.

### Go (`net/http` 1.22+, Gin, Echo, Fiber)
- Read routes from `engine.Routes()` (Gin) or `e.Routes()` (Echo) and convert `:id` to `{id}`.
- Go handlers don't carry request body struct types at runtime. An optional helper like `apiro.Describe(method, path, MyRequestStruct{})` lets you read struct tags (`json:"..."`, `validate:"..."`, `binding:"..."`) with `reflect`.
- Token check: `subtle.ConstantTimeCompare([]byte(expected), []byte(provided)) == 1`.

### Node.js / TypeScript (NestJS, Express, Fastify)
- NestJS: inspect `ModulesContainer`, `MetadataScanner` and `class-validator` metadata.
- Fastify: hook `onRoute` to read route paths and JSON Schema (`schema.body`, `schema.querystring`, `schema.params`).
- Express: walk `app._router.stack`, optionally with Zod, Joi or TypeBox schemas.
- Token check: `crypto.timingSafeEqual(...)`.

---

## 5. Testing your SDK

You don't need Java or Maven. Test directly against Apiro Desktop or Apiro CLI:

```bash
# 1. Verify the HTTP endpoint and token
curl -i http://localhost:8000/apiro/manifest                              # Expect 401
curl -H "X-Apiro-Token: dev-token" http://localhost:8000/apiro/manifest  # Expect 200 JSON

# 2. Import into Apiro CLI (or Apiro Desktop -> File -> New Project)
apiro import my-sdk-test --from http://localhost:8000/apiro/manifest --token dev-token

# 3. Check project health and verify re-import doesn't duplicate routes
apiro doctor my-sdk-test
apiro update my-sdk-test --token dev-token
```

If you want strict schema validation, you can also run your JSON through the reference validator, `ManifestValidator.validate(...)` in `apiro-spec`.

---

## 6. Share your SDK

Have you built an Apiro SDK, or an early prototype, for Python, .NET, Go, Node.js, PHP, Ruby or another stack?

Open a thread on [flexitech-mm/apiro/issues](https://github.com/flexitech-mm/apiro/issues) with a link to your repository. We'd love to test it with you and feature community SDKs on the official Apiro website and documentation.
