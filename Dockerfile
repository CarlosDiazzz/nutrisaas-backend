# Etapa de compilación
FROM maven:3.9-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY .mvn .mvn
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B package -DskipTests

# Etapa de ejecución
FROM eclipse-temurin:17-jre-jammy
RUN groupadd --system nutrisaas && useradd --system --gid nutrisaas nutrisaas
WORKDIR /app
COPY --from=build /app/target/nutrisaas-backend-*.jar app.jar
USER nutrisaas
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
