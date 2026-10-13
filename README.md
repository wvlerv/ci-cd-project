# Foodly Backend

Foodly Backend is a Spring Boot web service for managing users, dishes, orders, nutrition data, and authentication for a food ordering and tracking application.

## Technology Stack

- Language: Java
- Framework: Spring Boot
- Build tool: Maven
- Database: PostgreSQL

## Build and Run with Docker

Build the Docker image:

```bash
docker build -t foodly-backend .
```

Run the container:

```bash
docker run --rm -p 8080:8080 ^
  -e DB_HOST=host.docker.internal ^
  -e DB_PORT=5432 ^
  -e DB_NAME=foodly_db ^
  -e DB_USER=foodly_user ^
  -e DB_PASSWORD=foodly_pass ^
  -e JWT_SECRET=your_secret_key_here ^
  -e JWT_EXPIRATION=86400000 ^
  foodly-backend
```

## Run Tests

```bash
./mvnw test
```
