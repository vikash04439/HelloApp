# HelloApp Implementation Guide

## Microservice Architecture (Module Split)

HelloApp is a Maven multi-module project producing **two independently deployable Spring Boot services**:

```
HelloApp/                 (parent pom, packaging=pom)
â”œâ”€â”€ helloapp-api/         Employee REST API â€” owns the datasource      â†’ port 8081
â”‚   â””â”€â”€ com.learn.rest.HelloApp (controllers, service, repository,
â”‚       entity, dto, security + transaction filters)
â””â”€â”€ helloapp-gui/         Thymeleaf GUI + BFF proxy (user entry point)  â†’ port 8080
    â””â”€â”€ com.learn.rest.hellogui (WelcomeController, ApiProxyController,
        RestClientConfig, SecurityConfig)
```

**Request flow**

```
Browser â†’ helloapp-gui (8080)
            â”œâ”€â”€ serves /dashboard, /employees (Thymeleaf)
            â””â”€â”€ ApiProxyController forwards /api/v1/employees
                /api/v1/employees/** â†’ helloapp-api (8081) â†’ database
```

The browser only talks to the GUI. The GUI authenticates the user (Basic Auth) and
forwards the incoming `Authorization` header to the API, so the frontend JavaScript keeps
using same-origin relative URLs unchanged. The GUI's security user must match the API's.

### Running locally

```bash
# Build everything (both modules)
./mvnw clean install

# Terminal 1 â€” API (port 8081)
./mvnw -pl helloapp-api spring-boot:run

# Terminal 2 â€” GUI (port 8080)
./mvnw -pl helloapp-gui spring-boot:run
```

Then open `http://localhost:8080` (user `partner` / password `partner123`).
To point the GUI at a different API, set `API_BASE_URL` (e.g. `API_BASE_URL=http://localhost:9090`).

For containerized runs see `DOCKER_GUIDE.md`.

---

## Spring Security - Both Options Implemented

### âœ… Implementation Complete

Both `application.properties` and `SecurityConfig.java` are now working **together**.

---

## How It Works

### **1. application.properties** (Credential Storage)
```properties
spring.security.user.name=admin
spring.security.user.password=admin123
```

### **2. SecurityConfig.java** (Credential Reading & Security Rules)
- **Reads** username and password from `application.properties` using `@Value` annotation
- **Encodes** password using BCrypt
- **Creates** in-memory user with ADMIN and USER roles
- **Applies** security rules

---

## Authentication Rules (Current Configuration)

| Endpoint | Authentication Required | Notes |
|----------|-------------------------|-------|
| `/h2-console/**` | âŒ NO | Public access, no login needed |
| All other endpoints | âœ… YES | Requires Basic Auth credentials |
| `/api/v1/employees/**` | âœ… YES | Requires authentication |
| `/hello` | âœ… YES | Requires authentication |

---

## Testing the Configuration

### **1. Access REST API with Authentication**

**Using cURL:**
```bash
curl -u admin:admin123 http://localhost:8080/api/v1/employees
```

**Using Postman:**
1. Go to **Authorization** tab
2. Select **Basic Auth**
3. Username: `admin`
4. Password: `admin123`
5. Send request

**Expected Response:**
```
Status: 200 OK
(with employee data)
```

### **2. Access without Authentication**

```bash
curl http://localhost:8080/api/v1/employees
```

**Expected Response:**
```
Status: 401 Unauthorized
```

### **3. Access H2 Console (No Authentication Required)**

Open browser: `http://localhost:8080/h2-console`

Login credentials:
- Username: `sa`
- Password: (leave blank)
- JDBC URL: `jdbc:h2:mem:testdb`

---

## Changing Credentials

### **Simple Method: Edit application.properties**

```properties
spring.security.user.name=yourUsername
spring.security.user.password=yourPassword123
```

Then restart the application. `SecurityConfig.java` will automatically pick up the new values.

### **No Java code changes needed!**

---

## Current Configuration Summary

```
â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
â”‚   application.properties                    â”‚
â”‚   â”œâ”€ spring.security.user.name=admin       â”‚
â”‚   â””â”€ spring.security.user.password=admin123â”‚
â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”¬â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
               â”‚ (read by)
               â–¼
â”Œâ”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”
â”‚   SecurityConfig.java                       â”‚
â”‚   â”œâ”€ @Value injects credentials            â”‚
â”‚   â”œâ”€ BCrypt encodes password               â”‚
â”‚   â”œâ”€ Creates in-memory user                â”‚
â”‚   â””â”€ Applies security rules:               â”‚
â”‚       âœ“ H2 console: public access         â”‚
â”‚       âœ“ All others: authentication        â”‚
â””â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”˜
```

---

## Benefits of This Approach

âœ… **Separation of Concerns:** Credentials in properties, logic in config class
âœ… **Easy to Change:** Edit one property file, no code compilation needed
âœ… **Secure:** BCrypt password encoding
âœ… **Flexible:** Can change credentials per environment (dev, test, prod)
âœ… **Professional:** Industry-standard approach

---

## Next Steps

1. **Build and Run:**
   ```bash
   mvn clean install
   mvn spring-boot:run
   ```

2. **Test Endpoints:**
   - Try accessing `/api/v1/employees` without credentials â†’ 401 Unauthorized
   - Try accessing with `admin:admin123` â†’ Success!
   - Try accessing `/h2-console` â†’ No authentication needed

3. **Optional: Change Credentials**
   - Edit `application.properties`
   - Change `spring.security.user.name` and `spring.security.user.password`
   - Restart the application

---

## Important Notes

âš ï¸ **For Production:**
- Use strong passwords (12+ characters, mixed case, numbers, special chars)
- Store passwords in environment variables or external secrets vault
- Never hardcode sensitive data in source code
- Use HTTPS/SSL
- Consider OAuth2 or JWT for API authentication
- Use database-backed user management instead of in-memory

---

## Troubleshooting

| Problem | Solution |
|---------|----------|
| 401 Unauthorized on API calls | Send Basic Auth header with `admin:admin123` |
| H2 console shows login dialog | Use H2 database credentials (sa, blank password) |
| Changes not taking effect | Restart the Spring Boot application |
| Wrong credentials error | Check `application.properties` for typos |

---

