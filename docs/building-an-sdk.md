# Build an Apiro SDK for Your Language

Want to bring **[Apiro Desktop & CLI](https://github.com/flexitech-mm/apiro)** to **Python (Django / FastAPI / Flask)**, **C# / .NET**, **Go**, **Node.js / TypeScript**, **PHP (Laravel)**, **Ruby (Rails)**, or **Rust**?

**Community SDKs are warmly welcomed!** You are completely free to design your library in whatever way feels most natural for your language and framework—choose your own package name, architecture, config style, dependencies, and license.

Apiro Desktop and CLI only care about **two things**:
1. **How they fetch the manifest** (`GET /apiro/manifest` with the `X-Apiro-Token` header, or a local JSON file).
2. **The final Manifest v1 JSON pattern** returned by your SDK.

Everything else is up to you. You can start small (just listing routes and path parameters) and add request schemas, validation rules, or auth detection over time.

---

## 1. The 30-Second Minimal Contract

If your SDK outputs JSON matching this shape, **Apiro Desktop and CLI will import it immediately**:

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

More complete examples (minimal, nested DTOs, generics, conditions, security) are in [`apiro-spec/src/main/resources/examples/`](../apiro-spec/src/main/resources/examples/).

---

## 2. Required Endpoint & Token Contract

If your SDK exposes a live HTTP endpoint (so developers can connect directly from Apiro Desktop or run `apiro import <name> --from http://localhost:8000/apiro/manifest --token ...`):

| Item | Requirement |
| --- | --- |
| **Route** | `GET /apiro/manifest` (under the app's base/context path if mounted under one). |
| **Auth header** | `X-Apiro-Token` — verify with a constant-time comparison (`hmac.compare_digest` in Python, `CryptographicOperations.FixedTimeEquals` in C#, `subtle.ConstantTimeCompare` in Go, `crypto.timingSafeEqual` in Node.js). |
| **Invalid / missing token** | Return `401 Unauthorized` with `Cache-Control: no-store`. |
| **Valid token** | Return `200 OK`, `Content-Type: application/json; charset=utf-8`, and `Cache-Control: no-store`. |
| **Safe default** | Keep the endpoint **disabled by default** so nobody accidentally exposes internal routes in production. When enabled without a configured token, generate a random token and print it once at startup. |

> **Static export also works:** If your tool generates a `.json` file at build/startup time instead of serving HTTP, developers can import it directly with `apiro import <name> --from ./apiro-manifest.json` or **File → Import** in Apiro Desktop.

---

## 3. Required Manifest v1 JSON Pattern

### Top-Level Fields

| Field | Required? | Notes |
| --- | --- | --- |
| `manifestVersion` | **Yes** | Must be integer `1`. |
| `generator` | **Yes** | Object with at least `"name"` (e.g. `"apiro-django"`). Optional: `version`, `framework`, `frameworkVersion`. |
| `endpoints` | **Yes** | Array of endpoints (use `[]` if none). |
| `source` | Optional | `"runtime"`, `"build"`, or `"openapi"`. |
| `generatedAt` | Optional | UTC ISO-8601 timestamp (e.g. `"2026-12-14T10:15:30Z"`). |
| `application` | Optional | `{ "name", "contextPath", "servletPath" }` (omit if empty). |
| `errors` | Optional | Global error responses (`{ "exception", "status", "contentType", "schema", "handler" }`) from global exception handlers. |
| `schemas` | Optional | Map of reusable named object schemas referenced via `{"ref": "<key>"}` (max 500 entries). |

### Endpoint Fields

| Field | Required? | Notes |
| --- | --- | --- |
| `id` | **Yes** | Unique string per endpoint (keep it stable across restarts so `apiro update` updates existing requests instead of creating duplicates). |
| `method` | **Yes** | `"GET"`, `"POST"`, `"PUT"`, `"PATCH"`, `"DELETE"`, `"HEAD"`, `"OPTIONS"`, or `"ANY"`. |
| `path` | **Yes** | Must start with `/` and use `{paramName}` placeholders (e.g. convert Django `<int:id>` or Gin/Express `:id` to `{id}`). |
| `pattern` | Optional | Original framework pattern if it differs from `path` (e.g. `/orders/<int:id>/`). |
| `group` | Optional | Folder name shown in Apiro Desktop (controller, blueprint, router, or module name). |
| `name` | Optional | Handler/view/action function name. |
| `summary` | Optional | Short human-readable description or docstring summary. |
| `deprecated` | Optional | Set `true` only when deprecated (omit when `false`). |
| `consumes` / `produces` | Optional | Media type arrays (e.g. `["application/json"]`). |
| `conditions` | Optional | `{ "params": [...], "headers": [...] }` if the framework supports header/query route conditions. |
| `parameters` | Optional | Array of `{ "name", "in", "required", "defaultValue", "description", "schema" }`. Allowed `in` values: `"path"`, `"query"`, `"header"`, `"cookie"`, `"form"`, `"part"`. Every `{var}` in `path` should have a matching `"in": "path"` entry with `"required": true`. |
| `body` | Optional | `{ "contentType", "required", "schema" }`. |
| `responses` | Optional | Declared endpoint responses (`[{ "status": 200, "contentType": "application/json", "schema": { ... } }]`, status `100`–`599`). |
| `security` | Optional | `{ "authentication": { "status": "declared", "schemes": ["bearer"], "source": "configuration" }, "authorization": { "status": "declared", "access": "restricted" | "open", "source": "method-annotation" | "class-annotation" } }`. |
| `handler` | Optional | `{ "className", "methodName", "parameterTypes": [...] }`. |

### Schema Fields

Allowed `type` values: `"string"`, `"integer"`, `"number"`, `"boolean"`, `"array"`, `"object"`, `"file"`, `"any"`.

- **Reference to `schemas`:** Use `{"ref": "SchemaKey"}` on its own (no sibling fields like `type` or `title`), and make sure `"SchemaKey"` exists in top-level `schemas`.
- **Objects:** `"type": "object"`, `"properties": { ... }`, optional `"required": ["fieldA"]` (every required field should exist in `properties`).
- **Arrays:** `"type": "array"`, `"items": { ... }`.
- **Enums:** Use **`"enumValues": ["OPEN", "CLOSED"]`** *(note the key name is `enumValues`, not `enum`)*.
- **Constraints (all optional):** `format` (e.g. `int32`, `int64`, `uuid`, `email`, `date-time`), `nullable`, `minimum`, `maximum`, `minLength`, `maxLength`, `pattern`, `minItems`, `maxItems`, `example`.

### Clean JSON Tips (Recommended, Not Scary)

To keep diffs clean and avoid noisy updates when users re-import:
- **Omit unused fields** instead of writing `null`, `false`, `""`, `[]`, or `{}` (except top-level `"endpoints": []`, which is always required).
- **Sort deterministically:** sort `endpoints` by `(path, method, id)` and sort `schemas` keys alphabetically.
- **Keep whole numbers clean:** emit `1` rather than `1.0` for integer limits like `minLength` or `minimum`.
- **Break circular DTO references:** put named models in `schemas` and point to them with `{"ref": "..."}` (and cap recursion depth, e.g. 5 levels).
- **Exclude `/apiro/manifest` itself** so the manifest doesn't list its own metadata endpoint.

---

## 4. Quick Starting Ideas by Ecosystem

These are **starting hints**, not strict rules—implement whatever fits your framework best:

### Python (Django / DRF / FastAPI / Flask)
- **Django / DRF:** Walk `django.urls.get_resolver().url_patterns`. Convert `<int:id>` / `<uuid:pk>` / `<slug:slug>` to `{id}` with matching `schema.type`/`format`. Read DRF `Serializer.get_fields()` for body schemas and `permission_classes` (`AllowAny` vs `IsAuthenticated`) for `security`.
- **FastAPI:** Walk `app.routes` (`APIRoute`) and read Pydantic v2 `BaseModel.model_fields` directly.
- **Token check:** `hmac.compare_digest(expected.encode(), provided.encode())`.

### C# / .NET (ASP.NET Core)
- Inject `IApiDescriptionGroupCollectionProvider` (supports both MVC Controllers and Minimal APIs) and map `app.MapApiroManifest()`.
- Translate `{id:int}` / `{id:guid}` route constraints to `{id}` + schema types.
- Read `[JsonPropertyName]`, `[JsonIgnore]`, `DataAnnotations` (`[Required]`, `[StringLength]`, `[Range]`, `[EmailAddress]`, `[RegularExpression]`), and `[Authorize]` / `[AllowAnonymous]`.
- **Token check:** `CryptographicOperations.FixedTimeEquals(...)`.

### Go (`net/http` 1.22+, Gin, Echo, Fiber)
- Read routes from `engine.Routes()` (Gin) or `e.Routes()` (Echo) and convert `:id` → `{id}`.
- Because Go handlers don't carry request-body struct types at runtime, an optional helper like `apiro.Describe(method, path, MyRequestStruct{})` lets you inspect struct tags (`json:"..."`, `validate:"..."`, `binding:"..."`) with `reflect`.
- **Token check:** `subtle.ConstantTimeCompare([]byte(expected), []byte(provided)) == 1`.

### Node.js / TypeScript (NestJS, Express, Fastify)
- **NestJS:** Inspect `ModulesContainer` + `MetadataScanner` + `class-validator` metadata.
- **Fastify:** Hook `onRoute` to read route paths and JSON Schema (`schema.body`, `schema.querystring`, `schema.params`) directly.
- **Express:** Walk `app._router.stack` (optionally pairing with Zod / Joi / TypeBox schemas).
- **Token check:** `crypto.timingSafeEqual(...)`.

---

## 5. How to Test Your SDK

You don't need Java or Maven to verify your SDK—just test directly against **Apiro Desktop** or **Apiro CLI**:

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

*(Optional)* If you want strict schema validation against the reference validator, you can also run your JSON through `ManifestValidator.validate(...)` in `apiro-spec`.

---

## 6. Join In & Share Your SDK

Built an Apiro SDK (or even an early prototype) for Python, .NET, Go, Node.js, PHP, Ruby, or another stack?

Open a thread on **[flexitech-mm/apiro/issues](https://github.com/flexitech-mm/apiro/issues)** with a link to your repository—we'd love to test it with you and feature community SDKs on the official Apiro website and documentation!
