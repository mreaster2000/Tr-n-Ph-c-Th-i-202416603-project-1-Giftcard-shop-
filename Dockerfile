# Root multi-stage Dockerfile bundling BOTH Spring Boot backend and ../frontend assets
# Ideal for 1-click cloud deploy on Render, Railway, Koyeb, or Fly.io
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app/backend
COPY backend/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/backend/target/*.jar app.jar
COPY frontend ./frontend
ENV FRONTEND_DIR=/app/frontend
EXPOSE 5432
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-5432} -jar /app/app.jar"]
