# HelloApp REST API Documentation

REST API reference for the **HelloApp Employee API** (Spring Boot). Use this to integrate a frontend application with the Employee Management API.

As of the microservice split, the API runs as its own service (`helloapp-api`) on port **8081**. The same endpoints are also reachable on port **8080** through the `helloapp-gui` BFF proxy (which is what the bundled UI uses). Examples below use the GUI entry point `http://localhost:8080`; substitute `http://localhost:8081` to call the API service directly.

---

## 1. General Information

| Item | Value |
|------|-------|
| API service base URL (direct) | `http://localhost:8081` |
| Via GUI proxy | `http://localhost:8080` |
| Default API port | `8081` (configurable via `server.port`) |
| Context path | none (endpoints are served from root) |
| Content type | `application/json` |
| Character set | `UTF-8` |

> Endpoints are versioned under `/api/v1/employees`, e.g. `http://localhost:8081/api/v1/employees`.

---

## 2. Authentication

The API uses **HTTP Basic Authentication**. All Employee endpoints require valid credentials.

| Credential | Default value |
|------------|---------------|
| Username | `partner` |
| Password | `partner123` |

Credentials are configured in `application.properties` (`spring.security.user.name` / `spring.security.user.password`) and should be overridden per environment.

**How to send credentials** — add an `Authorization` header with the Base64-encoded `username:password`:

```
Authorization: Basic cGFydG5lcjpwYXJ0bmVyMTIz
```

`cGFydG5lcjpwYXJ0bmVyMTIz` is `Base64("partner:partner123")`.

### Public (no authentication) endpoints
- `GET /` (redirects to `/dashboard`)
- `GET /welcome`
- `GET /dashboard`
- Static resources: `/css/**`, `/js/**`, `/images/**`, `/favicon.ico`
- `GET /h2-console/**` (development database console)

All other endpoints return **401 Unauthorized** without valid credentials.

> **CORS:** No CORS configuration is currently defined. For a browser frontend served from a different origin, CORS must be enabled server-side (see [Frontend Integration Notes](#8-frontend-integration-notes)).

---

## 3. Standard Response Envelope

Every Employee endpoint returns a consistent JSON envelope (`ApiResponse`):

```json
{
  "transactionId": "D-20260927122135-000123",
  "message": "Human-readable status message",
  "data": { },
  "timestamp": "2026-09-27T12:21:35.123"
}
```

| Field | Type | Description |
|-------|------|-------------|
| `transactionId` | string | Unique per-request trace ID (also useful for support/log correlation). |
| `message` | string | Human-readable description of the result. |
| `data` | object / array / null | The payload (an `Employee`, a list of employees, or `null`). |
| `timestamp` | string (ISO-8601) | Server time when the response was generated. |

---

## 4. Employee Model

| Field | Type | Nullable | Notes |
|-------|------|----------|-------|
| `id` | number (long) | read-only | Auto-generated primary key. |
| `name` | string | no | Employee name. |
| `email` | string | no | Employee email. |
| `department` | string | yes | Department name. |
| `isActive` | boolean | no | Active flag. Serialized as `isActive` in JSON. |
| `status` | string (1 char) | no | Single-character status. Defaults to `"Y"` on create if omitted/blank. `"D"` is reserved for soft-deleted employees. |
| `createdOn` | string (ISO-8601) | read-only | Set automatically on creation. |
| `modifiedOn` | string (ISO-8601) | read-only | Updated automatically on modification. |

**Example Employee object:**

```json
{
  "id": 1,
  "name": "Jane Doe",
  "email": "jane.doe@example.com",
  "department": "Engineering",
  "isActive": true,
  "status": "Y",
  "createdOn": "2026-09-27T10:15:00",
  "modifiedOn": "2026-09-27T10:15:00"
}
```

---

## 5. Endpoints

### 5.1 List Active Employees

```
GET /api/v1/employees
```
Returns a page of employees where `isActive = true` (`active=true` is the default).

- **Auth:** Required
- **Success:** `200 OK`
- **Query params:** `page` (0-based, default `0`), `size` (default `20`, max `100`), `sort` (`property,asc|desc`, default `id`; repeatable, e.g. `sort=name,asc&sort=id,desc`). An unknown sort property returns `400`.

**Response `200`:**
```json
{
  "transactionId": "D-...",
  "message": "Active (is_active=true) employees fetched successfully",
  "data": [
    {
      "id": 1,
      "name": "Jane Doe",
      "email": "jane.doe@example.com",
      "department": "Engineering",
      "isActive": true,
      "status": "Y",
      "createdOn": "2026-09-27T10:15:00",
      "modifiedOn": "2026-09-27T10:15:00"
    }
  ],
  "timestamp": "2026-09-27T12:21:35.123",
  "statusCode": "200",
  "pagination": { "page": 0, "size": 20, "totalElements": 1, "totalPages": 1, "sort": "id: ASC" }
}
```
If none are found, still returns `200 OK` with an empty `data` array and the message `"No active (is_active=true) employees found"`.

---

### 5.2 List Inactive Employees

```
GET /api/v1/employees?active=false
```
Returns a page of employees where `isActive = false`, with the same paging and sorting params.

- **Auth:** Required
- **Success:** `200 OK`

Behaves like `GET /api/v1/employees` (active) but for inactive employees. Empty result returns `200 OK` with an empty array and message `"No inactive (is_active=false) employees found"`.

---

### 5.3 Get Employee by ID

```
GET /api/v1/employees/{id}
```

- **Auth:** Required
- **Path param:** `id` (long) — employee ID
- **Success:** `200 OK`
- **Not found:** `404 Not Found`

**Response `200`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee found successfully",
  "data": { "id": 1, "name": "Jane Doe", "email": "jane.doe@example.com", "department": "Engineering", "isActive": true, "status": "Y", "createdOn": "2026-09-27T10:15:00", "modifiedOn": "2026-09-27T10:15:00" },
  "timestamp": "2026-09-27T12:21:35.123"
}
```

**Response `404`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee not found with id: 99",
  "data": null,
  "timestamp": "2026-09-27T12:21:35.123"
}
```

---

### 5.4 Create Employee

```
POST /api/v1/employees
```

- **Auth:** Required
- **Content-Type:** `application/json`
- **Success:** `201 Created`
- **Validation/other error:** `400 Bad Request`

**Request body:**
```json
{
  "name": "John Smith",
  "email": "john.smith@example.com",
  "department": "Finance",
  "isActive": true,
  "status": "Y"
}
```
> `status` is optional — if omitted or blank, it defaults to `"Y"`. `id`, `createdOn`, `modifiedOn` are ignored/auto-generated.

**Response `201`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee has been successfully created",
  "data": { "id": 5, "name": "John Smith", "email": "john.smith@example.com", "department": "Finance", "isActive": true, "status": "Y", "createdOn": "2026-09-27T12:21:35", "modifiedOn": "2026-09-27T12:21:35" },
  "timestamp": "2026-09-27T12:21:35.123"
}
```

**Response `400`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee could not be created: <reason>",
  "data": null,
  "timestamp": "2026-09-27T12:21:35.123"
}
```

---

### 5.5 Update Employee

```
PUT /api/v1/employees/{id}
```
Partial update — only non-null fields in the request body are applied.

- **Auth:** Required
- **Path param:** `id` (long)
- **Content-Type:** `application/json`
- **Success:** `200 OK`
- **Not found:** `404 Not Found`

**Request body (any subset of fields):**
```json
{
  "department": "Operations",
  "isActive": false
}
```
> Fields set to `null` (or omitted) are left unchanged. A blank `status` is ignored.

**Response `200`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee updated successfully",
  "data": { "id": 1, "name": "Jane Doe", "email": "jane.doe@example.com", "department": "Operations", "isActive": false, "status": "Y", "createdOn": "2026-09-27T10:15:00", "modifiedOn": "2026-09-27T12:30:00" },
  "timestamp": "2026-09-27T12:30:00.000"
}
```

**Response `404`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee not found with id: 99",
  "data": null,
  "timestamp": "2026-09-27T12:30:00.000"
}
```

---

### 5.6 Delete Employee (soft delete)

```
DELETE /api/v1/employees/{id}
```
The row is **not removed**: it is marked `isActive = false` and `status = "D"`. Soft-deleted employees are hidden everywhere — they are excluded from both list endpoints, and `GET`/`PUT`/`PATCH`/`DELETE` on their `id` return `404`. Their email stays reserved (a new employee cannot reuse it). Status `"D"` is reserved and cannot be set through `POST`, `PUT` or `PATCH` (`400`).

- **Auth:** Required
- **Path param:** `id` (long)
- **Success:** `200 OK`
- **Not found:** `404 Not Found`

**Response `200`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee deleted successfully",
  "data": null,
  "timestamp": "2026-09-27T12:30:00.000"
}
```

**Response `404`:**
```json
{
  "transactionId": "D-...",
  "message": "Employee not found with id: 99",
  "data": null,
  "timestamp": "2026-09-27T12:30:00.000"
}
```

---

### 5.7 System Info (Public)

```
GET /welcome
```
Returns application/runtime/OS info as JSON. **Not** wrapped in the `ApiResponse` envelope and does **not** require authentication. Useful as a health/info check.

**Response `200` (shape):**
```json
{
  "application": "Restful Hello World Application",
  "message": "Welcome from the App",
  "activeProfile": "uat",
  "serverPort": "8080",
  "logPath": "logs/default/helloapp.log",
  "java": { "version": "...", "vendor": "...", "jvmName": "..." },
  "os": { "name": "...", "version": "...", "arch": "..." },
  "runtime": { "availableProcessors": "8", "totalMemory": "256 MB", "freeMemory": "120 MB", "maxMemory": "4096 MB" },
  "serverStartTime": "2026-09-27 10:00:00",
  "uptime": "0d 2h 21m 35s",
  "timestamp": "2026-09-27 12:21:35"
}
```

---

## 6. Endpoint Summary

| Method | Path | Auth | Success | Description |
|--------|------|------|---------|-------------|
| GET | `/api/v1/employees` (`?active=true` default) | ✅ | 200 | List active employees |
| GET | `/api/v1/employees?active=false` | ✅ | 200 | List inactive employees |
| GET | `/api/v1/employees/{id}` | ✅ | 200 / 404 | Get one employee |
| POST | `/api/v1/employees` | ✅ | 201 / 400 | Create employee |
| PUT / PATCH | `/api/v1/employees/{id}` | ✅ | 200 / 404 / 409 | Partial update employee |
| DELETE | `/api/v1/employees/{id}` | ✅ | 200 / 404 | Soft-delete employee |
| GET | `/welcome` | ❌ | 200 | System info (no envelope) |

---

## 7. HTTP Status Codes

| Code | Meaning in this API |
|------|---------------------|
| `200 OK` | Successful GET/PUT/DELETE, or list request (even when empty). |
| `201 Created` | Employee successfully created. |
| `400 Bad Request` | Employee could not be created (see `message`). |
| `401 Unauthorized` | Missing/invalid Basic Auth credentials. |
| `404 Not Found` | Employee with the given `id` does not exist. |

---

## 8. Frontend Integration Notes

- **Base URL:** Point the frontend at `http://<host>:8080`.
- **Authentication:** Every Employee request must include the `Authorization: Basic <base64>` header. Never hard-code credentials in shipped frontend code — proxy through a backend-for-frontend or use environment configuration.
- **Envelope:** Read the payload from the `data` field; use `message` for user-facing feedback and `transactionId` for support/log correlation.
- **`isActive` field:** Serialized as `isActive` (not `active`) — match this key exactly in the frontend model.
- **Partial updates:** `PUT`/`PATCH /api/v1/employees/{id}` accept a subset of fields; omit or send `null` for fields you don't want to change.
- **CORS:** Not currently configured. If the frontend runs on a different origin (e.g. `http://localhost:3000`), enable CORS on the server, for example:
  ```java
  // Add to a @Configuration class
  @Bean
  public WebMvcConfigurer corsConfigurer() {
      return new WebMvcConfigurer() {
          @Override
          public void addCorsMappings(CorsRegistry registry) {
              registry.addMapping("/**")
                      .allowedOrigins("http://localhost:3000")
                      .allowedMethods("GET", "POST", "PUT", "DELETE")
                      .allowedHeaders("*")
                      .allowCredentials(true);
          }
      };
  }
  ```
  CSRF is already disabled server-side, so state-changing requests (POST/PUT/DELETE) do not require a CSRF token.

---

## 9. Example Requests (cURL)

```bash
# List active employees
curl -u partner:partner123 http://localhost:8080/api/v1/employees

# Get one employee
curl -u partner:partner123 http://localhost:8080/api/v1/employees/1

# Create an employee
curl -u partner:partner123 -X POST http://localhost:8080/api/v1/employees \
  -H "Content-Type: application/json" \
  -d '{"name":"John Smith","email":"john.smith@example.com","department":"Finance","isActive":true}'

# Update an employee (partial)
curl -u partner:partner123 -X PUT http://localhost:8080/api/v1/employees/1 \
  -H "Content-Type: application/json" \
  -d '{"department":"Operations","isActive":false}'

# Delete an employee
curl -u partner:partner123 -X DELETE http://localhost:8080/api/v1/employees/1

# Public system info
curl http://localhost:8080/welcome
```

## 10. Example (JavaScript fetch)

```javascript
const BASE_URL = "http://localhost:8080";
const authHeader = "Basic " + btoa("partner:partner123");

// List active employees
async function getActiveEmployees() {
  const res = await fetch(`${BASE_URL}/api/v1/employees`, {
    headers: { "Authorization": authHeader }
  });
  const body = await res.json();
  return body.data; // array of employees
}

// Create an employee
async function createEmployee(employee) {
  const res = await fetch(`${BASE_URL}/api/v1/employees`, {
    method: "POST",
    headers: {
      "Authorization": authHeader,
      "Content-Type": "application/json"
    },
    body: JSON.stringify(employee)
  });
  const body = await res.json();
  if (!res.ok) throw new Error(body.message);
  return body.data;
}
```
