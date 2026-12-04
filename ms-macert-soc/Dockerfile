FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10011 macert
COPY --from=build /app/target/ms-macert-soc-*.jar app.jar
USER macert
EXPOSE 8011
ENTRYPOINT ["java", "-jar", "app.jar"]
