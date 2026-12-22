# syntax=docker/dockerfile:1
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# The cache keeps the libraries between builds, also when pom.xml changes.
RUN --mount=type=cache,target=/root/.m2 sh mvnw --batch-mode -q -DskipTests package \
    && java -Djarmode=tools -jar target/erp-api-*.jar extract --layers --destination layers --application-filename app.jar

FROM eclipse-temurin:25-jre
RUN useradd --system --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
# Libraries change rarely, so a new version of the code adds only a small layer.
COPY --from=build /build/layers/dependencies/ ./
COPY --from=build /build/layers/spring-boot-loader/ ./
COPY --from=build /build/layers/snapshot-dependencies/ ./
COPY --from=build /build/layers/application/ ./
USER app
ENV API_ADDRESS=0.0.0.0
EXPOSE 8080
# The image has neither curl nor wget.
HEALTHCHECK --interval=5s --timeout=3s --start-period=60s --start-interval=1s --retries=5 \
    CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8080 && printf 'GET /actuator/health/readiness HTTP/1.0\\r\\n\\r\\n' >&3 && grep -q UP <&3"]
# The rest of the memory is for threads, classes and buffers, which need over 200 MB when there is a crowd.
# Out of memory ends the program, so that the container starts again instead of working halfway.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
