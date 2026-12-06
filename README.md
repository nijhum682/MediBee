# MediBee — Smart Clinic & Hospital Management System

MediBee is a microservices-based healthcare and clinic management platform built with **Java 21**, **Spring Boot 3.5.7**, **Spring Cloud 2025.0.0**, **Thymeleaf**, and **PostgreSQL (Supabase)**. It digitizes the full outpatient clinical workflow from appointment booking and live serial queue tracking to vital signs, consultations, and A4 e-prescriptions.

---

## System Architecture

```mermaid
flowchart LR
    User["Browser / Client"] --> Web["web-app (:8090)\nThymeleaf UI & Spring Security"]
    Web --> GW["api-gateway (:8080)\nCentral Routing & Error Advice"]
    GW --> ID["identity-staff-service (:8081)\nAuth/JWT, Staff Approval, Doctor Directory"]
    GW --> AQ["appointment-queue-service (:8082)\nAvailability, Booking, Check-In, Live Queue"]
    GW --> PM["patient-medical-service (:8083)\nProfiles, Vitals, Consultation, E-Rx PDF"]
    ID --> DB[("PostgreSQL / Supabase")]
    AQ --> DB
    PM --> DB
    Prom["Prometheus (:9090) + Grafana (:3000)"] -. "/actuator/prometheus" .-> Web
    Prom -. "/actuator/prometheus" .-> GW
    Prom -. "/actuator/prometheus" .-> ID
    Prom -. "/actuator/prometheus" .-> AQ
    Prom -. "/actuator/prometheus" .-> PM
```

### Services & Modules

| Module | Port | Responsibility |
| --- | --- | --- |
| `web-app` | `8090` | Server-rendered Thymeleaf portals (Patient, Assistant, Doctor, Admin) & Spring Security |
| `api-gateway` | `8080` | Central API routing and normalized error handling (`GatewayErrorAdvice`) |
| `identity-staff-service` | `8081` | JWT authentication, patient/staff/admin registration, staff approval, doctor directory & assistant assignment |
| `appointment-queue-service` | `8082` | Doctor availability schedules, appointment booking, patient check-in, serial & live queue tracking |
| `patient-medical-service` | `8083` | Patient profiles, vital signs, clinical consultations, and A4 e-prescription PDF generation |

---

## Core Features

1. **Authentication, RBAC & Staff Approval** — Stateless JWT auth (`JwtService`, `JwtAuthenticationFilter`) with isolated portals for `PATIENT`, `ASSISTANT`, `DOCTOR`, and `ADMIN`, plus admin approval for pending staff accounts.
2. **Doctor Directory & Assistant Assignment** — Searchable doctor directory, admin-managed assistant pairing, and doctor selection of pending/unassigned assistants (`DoctorAssignmentService`).
3. **Doctor Availability & Appointment Booking** — Schedule window management with dynamic time-slot generation and double-booking prevention.
4. **Patient Check-In, Vitals & Live Serial Queue** — Real-time queue tracking (`SerialQueueService`, `LiveQueueTrackingService`) and assistant vital-signs recording before consultation.
5. **Consultation & A4 E-Prescription PDF** — Unified A4 e-prescription layout across doctor, patient portal, and downloadable PDF, with automatic queue completion.

---

## Design Patterns

- **Strategy Pattern:** `SlotAllocationStrategy` (`FixedIntervalSlotStrategy`, `BufferedSlotStrategy`, `SlotAllocationStrategyResolver`) and `SerialOrderQueueStrategy` for runtime slot and queue policies.
- **Facade Pattern:** `PatientClinicalFacade` and `VisitCompletionFacade` to coordinate multi-step clinical workflows behind clean controller boundaries.
- **Proxy Pattern:** `TokenGuardedSummaryProxy` wrapping `HttpProtectedSummaryGateway` for token-guarded medical summary access.
- **Factory Pattern:** `GatewayRestClientFactory` to standardize authenticated gateway `RestClient` construction.
- **Flyweight & Singleton Pattern:** `RoleAuthorityFlyweight` caching immutable `SimpleGrantedAuthority` instances in a `ConcurrentHashMap`.

---

## Team Ownership

| Member | Primary Service & Features | Shared / Cross-Cutting Duties |
| --- | --- | --- |
| **Munem Shahriar** | `identity-staff-service` (Auth, RBAC, Staff Approval, Doctor Directory & Assignment), Auth/Admin/Doctor UI | Security, UI layout & design pattern refactoring |
| **Masum1601** | `appointment-queue-service` (Availability, Booking, Check-In, Serial Queue & Live Queue Tracking) | `api-gateway` & CI setup |
| **Tamal Ghosh** | `patient-medical-service` (Profiles, Vitals, Consultation, A4 E-Prescription PDF, Clinical Workflow) | PostgreSQL/Flyway/Supabase setup, TTL Cache-Aside, Docker, Prometheus & Grafana monitoring, Testing Pyramid & CI updates |

---

## Running Locally & with Docker

### 1. Build & Run All Tests (Java 21)
```powershell
$env:GATEWAY_URL="http://127.0.0.1:59999"
.\mvnw.cmd -B verify
```

### 2. Run Full Application Stack with Docker
Copy `.env.example` to `.env`, configure database and JWT environment variables, and run:
```bash
docker compose up --build -d
```
The multi-stage `Dockerfile` builds any target module via `ARG MODULE` on `maven:3.9.9-eclipse-temurin-21` and runs it on `eclipse-temurin:21-jre` as non-root `USER 10001`.

### 3. Run Monitoring Stack (Prometheus & Grafana)
```bash
docker compose -f docker-compose.monitoring.yml up -d
```
- **Grafana:** `http://localhost:3000` (auto-provisioned `medibee-overview` dashboard tracking Service Health `UP/DOWN`, HTTP Request Rate, Average Latency, JVM Heap Memory, and HikariCP Active DB Connections)
- **Prometheus:** `http://localhost:9090` (scraping `/actuator/prometheus` targets)

---

## Testing & CI/CD

- **Balanced Testing Pyramid:** **165 verified tests** across **53 test files** (`118` Unit Tests + `47` Integration Tests, `0` failures).
- **GitHub Actions CI (`.github/workflows/ci.yml`):** Automatically runs `mvn -B verify` on every `push` and `pull_request` to `main` and `develop`, and supports manual one-click execution via `workflow_dispatch`.
- **Cloud Deployment:** Deployed on Railway (`web-app-production-97a0399e.up.railway.app`) with Supabase PostgreSQL persistence.
