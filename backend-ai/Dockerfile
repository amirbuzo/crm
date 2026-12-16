FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q package -DskipTests
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 --create-home app
WORKDIR /app
COPY --from=build /build/target/backend-ai-1.0.0.jar app.jar
USER 10001
ENV JAVA_TOOL_OPTIONS="-Xms256m -Xmx1g"
EXPOSE 8081
ENTRYPOINT ["java","-jar","/app/app.jar"]
