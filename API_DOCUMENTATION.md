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

> There is **no** `/api` prefix. Endpoints are mounted directly at the root, e.g. `http://localhost:8081/allemployee`.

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
| `status` | string (1 char) | no | Single-character status. Defaults to `"Y"` on create if omitted/blank. |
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
GET /allemployee
```
Returns all employees where `isActive = true`.

- **Auth:** Required
- **Success:** `200 OK`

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
  "timestamp": "2026-09-27T12:21:35.123"
}
```
If none are found, still returns `200 OK` with an empty `data` array and the message `"No active (is_active=true) employees found"`.

---

### 5.2 List Inactive Employees

```
GET /allemployee-notactive
```
Returns all employees where `isActive = false`.

- **Auth:** Required
- **Success:** `200 OK`

Behaves like `/allemployee` but for inactive employees. Empty result returns `200 OK` with an empty array and message `"No inactive (is_active=false) employees found"`.

---

### 5.3 Get Employee by ID

```
GET /employee/{id}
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
POST /addemployee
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
PUT /employee/{id}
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

### 5.6 Delete Employee

```
DELETE /employee/{id}
```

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
| GET | `/allemployee` | ✅ | 200 | List active employees |
| GET | `/allemployee-notactive` | ✅ | 200 | List inactive employees |
| GET | `/employee/{id}` | ✅ | 200 / 404 | Get one employee |
| POST | `/addemployee` | ✅ | 201 / 400 | Create employee |
| PUT | `/employee/{id}` | ✅ | 200 / 404 | Partial update employee |
| DELETE | `/employee/{id}` | ✅ | 200 / 404 | Delete employee |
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
- **Partial updates:** `PUT /employee/{id}` accepts a subset of fields; omit or send `null` for fields you don't want to change.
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
curl -u partner:partner123 http://localhost:8080/allemployee

# Get one employee
curl -u partner:partner123 http://localhost:8080/employee/1

# Create an employee
curl -u partner:partner123 -X POST http://localhost:8080/addemployee \
  -H "Content-Type: application/json" \
  -d '{"name":"John Smith","email":"john.smith@example.com","department":"Finance","isActive":true}'

# Update an employee (partial)
curl -u partner:partner123 -X PUT http://localhost:8080/employee/1 \
  -H "Content-Type: application/json" \
  -d '{"department":"Operations","isActive":false}'

# Delete an employee
curl -u partner:partner123 -X DELETE http://localhost:8080/employee/1

# Public system info
curl http://localhost:8080/welcome
```

## 10. Example (JavaScript fetch)

```javascript
const BASE_URL = "http://localhost:8080";
const authHeader = "Basic " + btoa("partner:partner123");

// List active employees
async function getActiveEmployees() {
  const res = await fetch(`${BASE_URL}/allemployee`, {
    headers: { "Authorization": authHeader }
  });
  const body = await res.json();
  return body.data; // array of employees
}

// Create an employee
async function createEmployee(employee) {
  const res = await fetch(`${BASE_URL}/addemployee`, {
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
