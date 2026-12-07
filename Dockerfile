# ---- build stage: compile the Java source ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir out && javac -d out src/saccotracker/*.java

# ---- run stage: small Java runtime only ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/out ./out
ENV PORT=10000
EXPOSE 10000
CMD ["java", "-Xmx300m", "-cp", "out", "saccotracker.Main"]
