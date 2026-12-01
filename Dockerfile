# ---------- Etapa 1: compilación ----------
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /workspace

# Primero solo los archivos de Gradle: la descarga de dependencias queda en caché
# mientras no cambie build.gradle.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon -q > /dev/null

COPY src ./src
# Las pruebas se ejecutan en desarrollo (./gradlew test); aquí solo se empaqueta.
RUN ./gradlew bootJar --no-daemon -x test \
    && find build/libs -name '*.jar' ! -name '*-plain.jar' -exec cp {} /workspace/app.jar \;

# ---------- Etapa 2: ejecución (solo JRE, usuario sin privilegios) ----------
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --home-dir /app app
COPY --from=build /workspace/app.jar /app/app.jar
COPY docker/entrypoint.sh /app/entrypoint.sh
RUN chmod 0555 /app/entrypoint.sh && chown -R app:app /app
USER app

# Ajustado al plan Free de Render (512 MB, 0.1 CPU): heap proporcional al contenedor,
# GC serial (menos memoria e hilos) y arranque más rápido con compilación C1.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k -Djava.security.egd=file:/dev/urandom" \
    PORT=10000

EXPOSE 10000
ENTRYPOINT ["/app/entrypoint.sh"]
