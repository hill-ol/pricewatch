# The whole app in one image: Spring Boot serves the API and the built React app on port 8080.
# Build from the repo root: docker build -t pricewatch .

# 1. Build the frontend.
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# 2. Build the backend, with the frontend inside it as static files.
FROM eclipse-temurin:21-jdk AS backend
WORKDIR /backend
COPY backend/.mvn/ .mvn/
COPY backend/mvnw backend/pom.xml ./
# Dependencies first, so a code change doesn't download them all again.
RUN ./mvnw -B -q dependency:go-offline
COPY backend/src/ src/
COPY --from=frontend /frontend/dist/ src/main/resources/static/
# The tests need Docker for Postgres, so CI runs them instead of this build.
RUN ./mvnw -B -q package -DskipTests

# 3. Run it, as a regular user rather than root.
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system app
COPY --from=backend /backend/target/*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
