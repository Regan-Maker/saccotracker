# ---- build stage: compile and package the Java application ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package

# ---- run stage: small Java runtime only ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/saccotracker.jar ./saccotracker.jar
ENV PORT=10000
EXPOSE 10000
CMD ["java", "-Xmx300m", "-jar", "saccotracker.jar"]
