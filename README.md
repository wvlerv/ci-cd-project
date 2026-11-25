# CI/CD Distributed Dishes System

This project contains a Spring Boot/JPA dishes service, a React frontend, a PostgreSQL database, a migration Job, Docker images, and a Helm chart.

## Technology Stack

- Backend: Java 21, Spring Boot, Spring Data JPA
- Frontend: React, Vite, Nginx
- Database: PostgreSQL
- Migration job: Spring Boot, PostgreSQL JDBC, JdbcTemplate
- Deployment: Kubernetes and Helm
- CI: GitHub Actions

## Run Locally

```powershell
# Database
docker compose up -d

# Backend
.\mvnw.cmd spring-boot:run

# Frontend
cd frontend
npm.cmd install
npm.cmd run dev

# Migration job
cd migration-job
mvn spring-boot:run
```

## Package the Docker Images

Backend:

```powershell
docker build -t ci-cd-backend .
```

Frontend:

```powershell
docker build -t ci-cd-frontend frontend
```

Migration job:

```powershell
docker build -t ci-cd-migration migration-job
```

## Package the Helm Chart

```powershell
helm lint k8s
helm package k8s --destination build-artifacts
```

The generated `.tgz` artifact is also uploaded by GitHub Actions as `helm-chart-artifact`.

## Install the Helm Chart

```powershell
helm upgrade --install foodly k8s \
  --set postgres.password=change-this-password \
  --set backend.image.repository=docker.io/YOUR_DOCKERHUB_USER/ci-cd \
  --set frontend.image.repository=docker.io/YOUR_DOCKERHUB_USER/ci-cd-frontend \
  --set migration.image.repository=docker.io/YOUR_DOCKERHUB_USER/ci-cd-migration
```

Check the installation:

```powershell
kubectl get pods
kubectl get jobs
kubectl get pvc
```

The migration Job runs after install or upgrade and creates/seeds the `dishes` table before application use.
