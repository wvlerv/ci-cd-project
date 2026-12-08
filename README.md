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

## DatabaseBackup custom controller

Register the custom resource:

```powershell
kubectl apply -f k8s-backup/databasebackup-crd.yaml
kubectl wait --for=condition=Established crd/databasebackups.backup.example.com
kubectl apply -f k8s-backup/demo
kubectl apply -f k8s-backup/databasebackup.yaml
```

Update the `users-db-connection` Secret with the real PostgreSQL host and credentials before creating the custom resource.

Demonstrate reconciliation:

```powershell
kubectl get databasebackups.backup.example.com -n demo
kubectl get cronjobs -n demo
kubectl edit databasebackup users-db-backup -n demo
kubectl delete cronjob users-db-backup -n demo
kubectl get cronjobs -n demo
```

Create and run a manual backup:

```powershell
kubectl create job backup-manual --from=cronjob/users-db-backup -n demo
kubectl wait --for=condition=complete job/backup-manual -n demo --timeout=120s
kubectl logs job/backup-manual -n demo
```

Validate the CRD:

```powershell
kubectl create --dry-run=server -f k8s-backup/demo/databasebackup-invalid-validation.yaml
```

Check controller permissions:

```powershell
$sa = "system:serviceaccount:demo:databasebackup-controller"
kubectl auth can-i list databasebackups.backup.example.com -n demo --as=$sa
kubectl auth can-i create cronjobs.batch -n demo --as=$sa
kubectl auth can-i list secrets -n demo --as=$sa
```
