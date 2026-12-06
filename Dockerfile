
# Stage 1: Build with JDK 21 and resolve the Prometheus client.
FROM maven:3.9.12-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
COPY src/main/ src/main/
RUN mvn -B -Dmaven.test.skip=true package

# Stage 2: Run with JRE 21
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/classes/ /app/classes/
COPY --from=build /src/target/dependency/ /app/lib/
ENV PORT=8080
EXPOSE 8080
USER 1000:1000
CMD ["java", "-cp", "/app/classes:/app/lib/*", "notes.NotesApp"]
