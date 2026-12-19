# Builds only flag-server as a JVM image; only the idle Render standby uses it (deploy it from Render's dashboard)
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
