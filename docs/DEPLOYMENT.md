# MediBee Docker & Deployment Guide

## 1. Local Docker Compose (PostgreSQL + All 5 Applications)
1. Copy `.env.example` to `.env` and set strong values for `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `JWT_SECRET` (at least 32 characters).
2. Build and start the full stack:
   ```bash
   docker compose up --build -d
   ```
3. `appointment-queue-service` runs with `SPRING_PROFILES_ACTIVE=postgres`, automatically executing Flyway migrations (`V1__create_appointments_table.sql` and `V2__add_appointment_booking_fields.sql`) against `appointment_db` before Hibernate validates the schema.

## 2. Cloud / VM Deployment Checklist
* **Reverse Proxy / TLS:** Expose only `web-app` (`8090`) and `api-gateway` (`8080`) behind HTTPS; keep `8081`, `8082`, `8083`, and PostgreSQL `5432` on a private Docker network.
* **Environment Variables Required in Production:**
  * `SPRING_PROFILES_ACTIVE=postgres`
  * `DB_URL`, `DB_USER`, `DB_PASSWORD` (separate restricted PostgreSQL users per service database in production)
  * `JWT_SECRET` (shared HS256 secret across `identity-staff-service`, `appointment-queue-service`, and `patient-medical-service`)
  * `IDENTITY_URL`, `APPOINTMENT_URL`, `MEDICAL_URL`, `GATEWAY_URL`
  * `HOSPITAL_TIME_ZONE=Asia/Dhaka`
* **Health Checks:** Every service exposes `/actuator/health` for container readiness/liveness probes.
