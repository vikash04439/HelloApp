<!-- Author: viku.agent -->

# HelloApp REST API Documentation

The API reference is **generated from the code** by [springdoc-openapi](https://springdoc.org) and is no longer maintained by hand. It is served by the `helloapp-api` service:

| What | URL (direct API service) |
|------|--------------------------|
| Swagger UI (browse and try endpoints) | `http://localhost:8081/swagger-ui.html` |
| OpenAPI 3 spec (JSON) | `http://localhost:8081/v3/api-docs` |

The JSON spec can be imported into Postman or fed to an OpenAPI client generator.

## Access

- Both URLs sit behind the same **HTTP Basic** authentication as the Employee endpoints (default `partner` / `partner123`, set via `spring.security.user.name` / `spring.security.user.password`). A browser prompts for the credentials; to call endpoints from Swagger UI use the **Authorize** button.
- Swagger UI is served by the API service only (`8081`, or `9090` for the SIT profile). The GUI service on `8080` proxies only `/api/v1/employees/**`, and its own pages (`/welcome`, `/dashboard`) are not part of the Employee API spec.
- The **prod** profile turns both URLs off (`springdoc.api-docs.enabled=false`, `springdoc.swagger-ui.enabled=false` in `application-prod.properties`).

## Keeping the docs current

The spec is built at runtime from the controllers and models, so a new or changed endpoint appears automatically. To improve what is shown, annotate the code in `helloapp-api`:

- `EmployeeController` - `@Operation` (summary/description) and `@ApiResponse` (status codes) per endpoint.
- `Employee`, `ApiResponse`, `PageInfo` - `@Schema` (descriptions, examples, read-only fields).
- `OpenApiConfig` - API title, description and the Basic-auth security scheme.

Bean-validation annotations (`@NotBlank`, `@Email`) are reflected as required fields automatically.

## Browser clients on another origin

CORS is not configured on the API. A browser app served from a different origin must either go through the GUI proxy or have CORS enabled server-side.