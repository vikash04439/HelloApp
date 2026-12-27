<!-- Author: vikash.k.prasad -->

# Docker Setup Guide for HelloApp

This guide explains how to build and run the HelloApp microservices with Docker.

HelloApp is split into **two independently deployable Spring Boot services**:

| Service | Module | Port | Role |
|---------|--------|------|------|
| `helloapp-gui` | `helloapp-gui/` | `8080` | Thymeleaf UI + BFF proxy (user entry point) |
| `helloapp-api` | `helloapp-api/` | `8081` | Employee REST API (owns the datasource) |

The browser talks only to the GUI (`8080`). The GUI forwards Employee API calls
(`/api/v1/employees/**`) to the API service over HTTP.

## Prerequisites

- Docker installed on your machine ([Download Docker](https://www.docker.com/products/docker-desktop))
- Docker Compose (usually comes with Docker Desktop)

## Method 1: Using Docker Build Command

Each module has its own Dockerfile. **The build context must be the repository root**
(the build needs the parent `pom.xml` and both module `pom.xml` files).

### Step 1: Build the Images

```bash
docker build -f helloapp-api/Dockerfile -t helloapp-api:latest .
docker build -f helloapp-gui/Dockerfile -t helloapp-gui:latest .
```

### Step 2: Run the Containers

```bash
# Start the API first
docker run -d -p 8081:8081 --name helloapp-api helloapp-api:latest

# Start the GUI, pointing it at the API
docker run -d -p 8080:8080 --name helloapp-gui \
  -e API_BASE_URL=http://host.docker.internal:8081 \
  helloapp-gui:latest
```

> On Linux, replace `host.docker.internal` with the API container IP or run both on a
> shared Docker network. Docker Compose (Method 2) wires this automatically.

### Step 3: Access the Application

- GUI (dashboard + employee UI): `http://localhost:8080`
- API (direct, Basic auth `partner` / `partner123`): `http://localhost:8081/api/v1/employees`
- Swagger UI (generated API docs, same Basic auth): `http://localhost:8081/swagger-ui.html` (OpenAPI JSON: `/v3/api-docs`)
- H2 Console (API): `http://localhost:8081/h2-console`

### Step 4: Stop & Remove the Containers

```bash
docker stop helloapp-gui helloapp-api
docker rm helloapp-gui helloapp-api
```

---

## Method 2: Using Docker Compose (Recommended)

### Step 1: Start Both Services

Navigate to the project root directory and run:

```bash
docker compose up --build
```

This builds and starts `helloapp-api` (8081) and `helloapp-gui` (8080). The GUI waits
for the API to become healthy, and `API_BASE_URL` is set to `http://helloapp-api:8081`
over the compose network. Open `http://localhost:8080`.

To run the MySQL-backed API (SIT profile) instead:

```bash
docker compose --profile sit up --build
```

This starts MySQL, `helloapp-api-sit` (9090) and `helloapp-gui-sit` (8085).

### Step 2: View Logs

```bash
docker compose logs -f
docker compose logs -f helloapp-gui   # single service
```

### Step 3: Stop the Application

```bash
docker compose down
```

This removes the containers but keeps the images.

---

## Advanced Commands

### View Docker Images

```bash
docker images
```

### View Running Containers

```bash
docker ps
```

### View All Containers (including stopped)

```bash
docker ps -a
```

### Remove an Image

```bash
docker rmi helloapp:latest
```

### Interactive Shell in Container

```bash
docker exec -it helloapp-container /bin/sh
```

### Push to Docker Registry (e.g., Docker Hub)

First, tag your image:
```bash
docker tag helloapp:latest yourusername/helloapp:latest
```

Then push:
```bash
docker push yourusername/helloapp:latest
```

---

## Understanding the Dockerfile

The provided Dockerfile uses a **multi-stage build** approach:

**Stage 1: Builder**
- Uses Maven image to compile and package the application
- Reduces final image size by not including Maven in the final image

**Stage 2: Runtime**
- Uses lightweight Alpine JRE 21 image
- Copies only the compiled JAR file
- Much smaller final image size (~200MB vs ~500MB without multi-stage)

---

## Environment Variables

You can override Spring Boot properties using environment variables:

```bash
docker run -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:h2:mem:testdb \
  -e SPRING_JPA_HIBERNATE_DDL_AUTO=create-drop \
  helloapp:latest
```

Or in docker-compose.yml:

```yaml
environment:
  - SPRING_DATASOURCE_URL=jdbc:h2:mem:testdb
  - SPRING_JPA_HIBERNATE_DDL_AUTO=create-drop
```

---

## Troubleshooting

### Container exits immediately
Check logs with: `docker logs helloapp-container`

### Port already in use
Use a different port: `docker run -p 9090:8080 helloapp:latest`

### Build fails with Maven dependencies
Clear Maven cache and try again:
```bash
docker build --no-cache -t helloapp:latest .
```

### H2 Console not accessible
Ensure `spring.h2.console.enabled=true` is set in application.properties

---

## Performance Optimization Tips

1. **Use Alpine images** - Already done in the Dockerfile for smaller size
2. **Layer caching** - Copy pom.xml before src to cache dependencies
3. **Remove dev tools** - In production, exclude spring-boot-devtools
4. **Health checks** - Already configured in the Dockerfile

---

## Example API Calls

Once running, you can test the endpoints:

```bash
# Test Hello Controller
curl http://localhost:8080/hello

# Get all employees
curl http://localhost:8080/api/v1/employees

# Add new employee
curl -X POST http://localhost:8080/api/v1/employees \
  -H "Content-Type: application/json" \
  -d '{"name":"John Doe","email":"john@example.com","status":"Y"}'
```

---

## Production Considerations

For production deployments, consider:

1. Use a managed database (production uses **Amazon RDS for MySQL** — see `deploy/aws/README.md`)
2. Set up environment-specific properties
3. Use secrets management for sensitive data
4. Implement logging aggregation
5. Use container orchestration (Kubernetes, Docker Swarm)
6. Implement proper network policies
7. Use resource limits in docker-compose or orchestration platform

---

## Next Steps

After building your Docker image, you can:
- Push to Docker Hub for sharing
- Deploy to cloud platforms (AWS ECS, Azure Container Instances, Google Cloud Run)
- Use with Kubernetes for orchestration
- Integrate with CI/CD pipelines

