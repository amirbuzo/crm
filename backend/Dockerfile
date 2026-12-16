FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q package -DskipTests
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/bond-crm-1.0.0.jar app.jar
USER 10001
ENTRYPOINT ["java","-Xmx768m","-jar","app.jar"]
