# Stage 1: Build React (Vite) frontend
FROM node:22-alpine AS frontend-build
WORKDIR /app/frontend
COPY frontend/package.json frontend/package-lock.json* ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

# Stage 2: Build Spring Boot backend JAR
FROM maven:3.9-eclipse-temurin-21 AS backend-build
WORKDIR /app
COPY pom.xml ./
COPY src ./src
RUN mvn -DskipTests clean package

# Stage 3: Single-origin runtime (Nginx + Spring Boot)
FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache nginx gettext
WORKDIR /app

COPY --from=backend-build /app/target/spendee-1.0.0.jar /app/app.jar
COPY --from=frontend-build /app/frontend/dist /usr/share/nginx/html
COPY docker/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY docker/start.sh /app/start.sh
RUN chmod +x /app/start.sh && mkdir -p /run/nginx

ENV PORT=8080
EXPOSE 8080

CMD ["/app/start.sh"]
