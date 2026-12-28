FROM maven:3.9-eclipse-temurin-25 AS build

ARG APP_MODULE
WORKDIR /workspace
COPY . .
RUN mvn -B -ntp -pl "${APP_MODULE}" -am package -DskipTests

FROM eclipse-temurin:25-jre

ARG APP_MODULE
WORKDIR /app
RUN groupadd --system ansible-wizard \
    && useradd --system --gid ansible-wizard --home-dir /app --no-create-home ansible-wizard \
    && chown ansible-wizard:ansible-wizard /app
COPY --from=build --chown=ansible-wizard:ansible-wizard "/workspace/${APP_MODULE}/target/${APP_MODULE}-0.0.1-SNAPSHOT.jar" app.jar
RUN --mount=type=bind,from=build,source=/workspace/aw-auth/src/main/docker/reset-aw-admin-password,target=/tmp/reset-aw-admin-password,ro \
    if [ "${APP_MODULE}" = "aw-auth" ]; then \
    cp /tmp/reset-aw-admin-password /app/reset-aw-admin-password \
    && chmod 0555 /app/reset-aw-admin-password; \
    fi
USER ansible-wizard:ansible-wizard
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=6 CMD ["bash", "-c", "</dev/tcp/127.0.0.1/8080"]
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
