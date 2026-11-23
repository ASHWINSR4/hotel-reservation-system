# Hotel Reservation System

A hotel room reservation system built with Java and Spring Boot. Guests search, book, and pay for rooms. Hotel staff manage bookings, check-in and check-out, billing, and room inventory. The application is designed with Object-Oriented Programming principles: Encapsulation, Inheritance, Polymorphism, Abstraction, and Composition.

> **Status:** project skeleton in place, feature development not started. The full requirements are in [`docs/PRD.md`](docs/PRD.md).

## Scope

**V1**
- User accounts and role-based access (Customer, Receptionist, Admin)
- Room types and room inventory management
- Room search, availability, booking, modification, and cancellation
- Payment processing with multiple payment methods, deposits, receipts, and refunds
- Reservation management: check-in, room assignment, check-out, no-show
- Audit log

**Later**
- V2: housekeeping and maintenance, reports and analytics, reviews, seasonal pricing and promo codes, SMS notifications
- V3: multi-property, loyalty points, channel manager integration, group bookings

## User roles

| Role | Purpose |
|---|---|
| Customer (Guest) | Search rooms, book, pay, and manage own bookings |
| Receptionist | Walk-in and phone bookings, check-in and check-out, billing |
| Admin / Manager | Manage rooms, rates, cancellation rule, staff accounts, refunds, and audit log |
| Housekeeping (V2) | Cleaning tasks and maintenance reports |

## Tech stack (planned)

| Layer | Choice |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot |
| Build tool | Maven |
| UI | Thymeleaf pages (to be confirmed) |
| Database | H2 for development, PostgreSQL or MySQL later (to be confirmed) |
| Payments | Third-party gateway in sandbox mode |

## Architecture

Layered and modular: **Controller → Service → Repository → Model**, with one package per PRD component. Payment methods sit behind an abstract `PaymentProcessor` class, so new methods can be added without changing the booking flow.

```
src/main/java/com/hotel/reservation/
├── user/           User Management
├── room/           Room & Inventory
├── booking/        Booking, search and availability
├── reservation/    Check-in, check-out, no-show
├── payment/        Payments, invoices, and payment processors
├── audit/          Audit log
├── notification/   Emails
├── housekeeping/   (V2)
└── common/         Config, exceptions, utilities
```

## Branches

- `main`: always working.
- `develop`: integration branch for finished features.
- `feature/*`: one branch per component. See [CONTRIBUTING.md](CONTRIBUTING.md).

## Documentation

- [Product Requirements (PRD)](docs/PRD.md)
- [Planned issues](docs/ISSUES.md)
- [Contributing guide](CONTRIBUTING.md)

## Getting started

### Prerequisites

- JDK 17 or newer (the project targets Java 17)
- No separate Maven install is needed. Use the Maven wrapper (`mvnw`).

### Build

```
./mvnw clean package        # macOS / Linux / Git Bash
mvnw.cmd clean package      # Windows cmd / PowerShell
```

### Test

```
./mvnw clean test
```

### Run

```
./mvnw spring-boot:run
```

The app starts on <http://localhost:8080> with the `dev` profile, which uses an in-memory H2 database (data is lost on restart).

- In the `dev` profile every URL is open (no login), so you can browse without an account. Other profiles require login. Real users and roles come with `feature/user-management`.
- H2 console: <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:mem:hoteldb`, user `sa`, empty password).

### Configuration

- `application.properties`: settings shared by all profiles. `dev` is the default profile.
- `application-dev.properties`: H2 database, SQL logging, and H2 console.

If `JAVA_HOME` points to an older JDK, set it to JDK 17 or newer before running the wrapper.
