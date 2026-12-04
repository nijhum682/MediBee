# MediBee Design Patterns (Member 2 — Appointment & Queue)

## 1. Strategy Pattern — Slot Allocation (`SlotAllocationStrategy`)
* **Purpose:** Decouple schedule-window slot splitting from `DoctorAvailabilityService` so different consultation scheduling policies (contiguous back-to-back slots vs. turnaround-buffered slots) can be added without modifying the availability workflow (Open/Closed Principle).
* **Owner:** Member 2 (`services/appointment-queue-service`)
* **Implementation:**
  * `SlotAllocationStrategy` (`availability/strategy/SlotAllocationStrategy.java`)
  * `FixedIntervalSlotStrategy` (`availability/strategy/FixedIntervalSlotStrategy.java`)
  * `BufferedSlotStrategy` (`availability/strategy/BufferedSlotStrategy.java`)
  * `SlotAllocationStrategyResolver` (`availability/strategy/SlotAllocationStrategyResolver.java`)
* **Tests:** `SlotAllocationStrategyTest.java`

```mermaid
classDiagram
    class DoctorAvailabilityService {
        +getAvailability(doctorId, date)
    }
    class SlotAllocationStrategyResolver {
        +resolve(ScheduleWindow) SlotAllocationStrategy
    }
    class SlotAllocationStrategy {
        <<interface>>
        +supports(ScheduleWindow) boolean
        +allocate(ScheduleWindow, int) List~SlotInterval~
    }
    class FixedIntervalSlotStrategy {
        +supports(ScheduleWindow) boolean
        +allocate(ScheduleWindow, int) List~SlotInterval~
    }
    class BufferedSlotStrategy {
        +supports(ScheduleWindow) boolean
        +allocate(ScheduleWindow, int) List~SlotInterval~
    }

    DoctorAvailabilityService --> SlotAllocationStrategyResolver
    SlotAllocationStrategyResolver --> SlotAllocationStrategy
    SlotAllocationStrategy <|.. FixedIntervalSlotStrategy
    SlotAllocationStrategy <|.. BufferedSlotStrategy
```

## 2. Repository & Port/Adapter Patterns
* **Repository:** `AppointmentRepository` (`JpaRepository<AppointmentEntity, UUID>`) owns all persistence against `appointment_db`.
* **Port / Adapter (Dependency Inversion):**
  * `AppointmentStore` → `JpaAppointmentStore` (`!local`) / `InMemoryAppointmentStore` (`local`)
  * `BookedSlotReader` → `JpaBookedSlotReader` (`!local`) / `InMemoryAppointmentStore` (`local`)
  * `DoctorScheduleClient` → `IdentityDoctorScheduleClient`
