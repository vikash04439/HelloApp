# ============================================================
# helloapp-api — Employee REST API microservice
# Build context MUST be the repository root:
#   docker build -f helloapp-api/Dockerfile -t helloapp-api .
# ============================================================

# Stage 1: Build
FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /app

# Copy parent + module poms first for dependency caching
COPY pom.xml .
COPY helloapp-api/pom.xml helloapp-api/pom.xml
COPY helloapp-gui/pom.xml helloapp-gui/pom.xml
RUN mvn -q -pl helloapp-api -am dependency:go-offline

# Copy sources and build only the API module (+ parent)
COPY helloapp-api/src helloapp-api/src
RUN mvn -q -pl helloapp-api -am clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/helloapp-api/target/helloapp-api.jar app.jar

# API listens on 8081 (default/uat profile)
EXPOSE 8081

ENV SPRING_PROFILES_ACTIVE=""

ENTRYPOINT ["java", "-jar", "app.jar"]
