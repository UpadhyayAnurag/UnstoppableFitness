# Stage 1: Build Spring Boot fat JAR with JDK 21 (matches pom.xml java.version=21 & Lombok)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Cache Maven dependencies first
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

# Stage 2: Runtime JRE (Debian-based for full AWT/ImageIO/Thumbnailator compatibility)
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as non-root user and prepare persistent uploads directory
RUN useradd --system --create-home --home-dir /app appuser \
    && mkdir -p /app/uploads \
    && chown -R appuser:appuser /app

COPY --from=build --chown=appuser:appuser /app/target/*.jar /app/app.jar

USER appuser

ENV JAVA_TOOL_OPTIONS="-Djava.awt.headless=true"
ENV STORAGE_LOCAL_DIR=/app/uploads

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
  CMD curl -fsS http://localhost:8080/api/v1/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
