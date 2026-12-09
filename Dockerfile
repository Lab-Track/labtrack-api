# Etapa 1: compila o jar com o Gradle Wrapper do projeto.
FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace

COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test

# Etapa 2: imagem final só com a JRE e o jar.
FROM eclipse-temurin:17-jre

# curl é usado pelo healthcheck do Coolify/Docker.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

RUN groupadd --system labtrack && useradd --system --gid labtrack --home /app labtrack

WORKDIR /app
# Fotos dos equipamentos: monte um volume persistente em /app/uploads.
RUN mkdir -p /app/uploads && chown -R labtrack:labtrack /app

COPY --from=build --chown=labtrack:labtrack /workspace/build/libs/*.jar /app/app.jar

USER labtrack

ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=America/Fortaleza \
    JAVA_OPTS="-XX:MaxRAMPercentage=75"

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fs http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
