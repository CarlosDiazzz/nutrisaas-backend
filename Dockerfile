# syntax=docker/dockerfile:1.7
# Etapa de compilación: las dependencias van en su propia capa y el repositorio de Maven en caché de BuildKit
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
RUN --mount=type=cache,target=/root/.m2 mvn -q -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests -Djacoco.skip=true

# Etapa de ejecución: JRE mínimo (Alpine). fontconfig/freetype los necesita AWT para generar los PDF de los planes.
FROM eclipse-temurin:17-jre-alpine
RUN apk add --no-cache fontconfig freetype ttf-dejavu \
    && addgroup -S nutrisaas && adduser -S -G nutrisaas nutrisaas
WORKDIR /app
COPY --from=build /app/target/nutrisaas-backend-*.jar app.jar
USER nutrisaas
EXPOSE 8080
# La JVM respeta el límite de memoria del contenedor: usa hasta el 75 % y deja el resto al sistema.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
