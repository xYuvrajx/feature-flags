# Builds only flag-server; Render runs this image (deployed by .github/workflows/flag-server.yml)
FROM eclipse-temurin:25-jdk AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY flag-server/pom.xml flag-server/
COPY flag-server/src/main flag-server/src/main
RUN sh mvnw -f flag-server/pom.xml package

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /build/flag-server/target/*.jar app.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "app.jar"]
