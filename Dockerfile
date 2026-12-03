# syntax=docker/dockerfile:1.7
# Etapa de compilación: las dependencias van en su propia capa y el repositorio de Maven en caché de BuildKit
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
RUN --mount=type=cache,target=/root/.m2 mvn -q -B dependency:go-offline
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B package -DskipTests -Djacoco.skip=true

# Etapa de ejecución
FROM eclipse-temurin:17-jre-jammy
RUN groupadd --system nutrisaas && useradd --system --gid nutrisaas nutrisaas
WORKDIR /app
COPY --from=build /app/target/nutrisaas-backend-*.jar app.jar
USER nutrisaas
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
