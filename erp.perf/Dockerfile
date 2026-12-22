# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN --mount=type=cache,target=/root/.m2 sh mvnw --batch-mode -q -DskipTests package

FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
COPY --from=build /build/target/erp-perf.jar app.jar
# The tables come from the migrations of the API: docker build --build-context migrations=<their directory>
COPY --from=migrations . ./migrations/
USER app
ENV PERF_MIGRATIONS=/app/migrations
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
