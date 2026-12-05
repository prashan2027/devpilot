# =============================================================================
# Devpilot Backend — Multi-stage Dockerfile
# Stage 1: Build the Spring Boot application with Maven
# =============================================================================
FROM maven:3.9.9-eclipse-temurin-21 AS builder

WORKDIR /build

# Copy only pom.xml first to cache dependencies
COPY pom.xml .
RUN mvn -q -e dependency:go-offline -B

# Copy source and build
COPY src ./src
RUN mvn -q -e package -DskipTests -B

# =============================================================================
# Stage 2: Run the application with a slim JRE
# =============================================================================
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Install curl for healthchecks
RUN apk add --no-cache curl

# Copy the fat JAR from builder
COPY --from=builder /build/target/devpilot-backend-0.1.0-SNAPSHOT.jar app.jar

# Create non-root user
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

# Expose Spring Boot port
EXPOSE 8080

# Healthcheck
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
  CMD curl -f http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]