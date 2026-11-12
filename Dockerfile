# syntax=docker/dockerfile:1
# -------------------------------------------------------------
# FLOWFORGE - Multi-Stage Container Build for Render
# -------------------------------------------------------------

# Stage 1: Build JAR using Eclipse Temurin JDK 25
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /build

# Copy Maven wrapper and dependencies specification
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

# Ensure wrapper has execution permissions
RUN chmod +x mvnw

# Download dependencies offline to optimize Docker layer caching
RUN ./mvnw dependency:go-offline -B || true

# Copy source code and build production package
COPY src/ ./src/
RUN ./mvnw clean package -DskipTests

# Stage 2: Minimal, secure runtime image
FROM eclipse-temurin:25-jre
WORKDIR /app

# Run as non-privileged user for security
RUN groupadd -r flowforge && useradd -r -g flowforge flowforge

# Copy built artifact from builder stage
COPY --from=builder /build/target/FLOWFORGE-*.jar /app/app.jar
RUN chown flowforge:flowforge /app/app.jar

USER flowforge

# Render automatically sets PORT=10000 (or other port) at runtime
ENV PORT=8080
EXPOSE ${PORT}

# JVM tuning flags for container environments
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-Dserver.port=${PORT}", "-jar", "/app/app.jar"]
