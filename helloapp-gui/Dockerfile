# ============================================================
# helloapp-gui — Thymeleaf GUI microservice (BFF proxy)
# Build context MUST be the repository root:
#   docker build -f helloapp-gui/Dockerfile -t helloapp-gui .
# ============================================================

# Stage 1: Build
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

# Copy parent + module poms first for dependency caching
COPY pom.xml .
COPY helloapp-api/pom.xml helloapp-api/pom.xml
COPY helloapp-gui/pom.xml helloapp-gui/pom.xml
RUN mvn -q -pl helloapp-gui -am dependency:go-offline

# Copy sources and build only the GUI module (+ parent)
COPY helloapp-gui/src helloapp-gui/src
RUN mvn -q -pl helloapp-gui -am clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/helloapp-gui/target/helloapp-gui.jar app.jar

# GUI listens on 8080 and proxies to the API at API_BASE_URL
EXPOSE 8080

ENV API_BASE_URL="http://localhost:8081"

ENTRYPOINT ["java", "-jar", "app.jar"]
