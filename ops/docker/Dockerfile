FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY . .
RUN chmod +x gradlew \
    && ./gradlew --no-daemon :web-app:bootJar \
    && cp "$(find web-app/build/libs -maxdepth 1 -type f -name '*.jar' ! -name '*-plain.jar' | head -n 1)" /workspace/app.jar \
    && test -s /workspace/app.jar

FROM eclipse-temurin:21-jre AS runtime-base
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system laptopgg \
    && useradd --system --gid laptopgg --home-dir /app --shell /usr/sbin/nologin laptopgg \
    && install -d -m 0755 -o laptopgg -g laptopgg /app
WORKDIR /app
USER laptopgg
EXPOSE 8080
ENV JAVA_OPTS=""
HEALTHCHECK --interval=30s --timeout=5s --start-period=120s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/actuator/health/readiness || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

FROM runtime-base AS runtime-jar
ARG JAR_FILE
COPY --chown=laptopgg:laptopgg ${JAR_FILE} /app/app.jar

FROM runtime-base AS runtime
COPY --from=build --chown=laptopgg:laptopgg /workspace/app.jar /app/app.jar
