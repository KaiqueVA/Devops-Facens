# --- build stage ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# baixa as dependencias primeiro (cache de camada do Docker)
COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# --- runtime stage ---
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/gateway.jar app.jar

EXPOSE 9000
HEALTHCHECK --interval=10s --timeout=3s --retries=5 --start-period=30s \
  CMD wget -qO- http://localhost:9000/actuator/health | grep -q UP || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
