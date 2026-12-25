# --- Build stage: compile the jar with Maven ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Copy only the pom first so dependency downloads are cached in their own
# layer and don't re-run just because a source file changed.
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests clean package

# --- Runtime stage: just a JRE + the jar, nothing else ---
# Ubuntu 24.04 (noble) base instead of Alpine: Temurin 17 on Alpine is
# x86_64-only, while noble is multi-arch (amd64 + arm64, e.g. OCI Ampere A1).
FROM eclipse-temurin:17-jre-noble
WORKDIR /app

RUN groupadd --system spring \
 && useradd --system --gid spring --no-create-home --shell /usr/sbin/nologin spring
COPY --from=build /app/target/blog-0.0.1-SNAPSHOT.jar app.jar
USER spring:spring

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=5 \
    CMD wget -qO- http://localhost:8080/api/categories >/dev/null 2>&1 || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
