# Hotel Reservation System

A hotel room reservation system built with Java and Spring Boot. Guests search, book, and pay for rooms. Hotel staff manage bookings, check-in and check-out, billing, and room inventory. The application is designed with Object-Oriented Programming principles: Encapsulation, Inheritance, Polymorphism, Abstraction, and Composition.

> **Status:** project skeleton and sign in are in place; other features are not started. The full requirements are in [`docs/PRD.md`](docs/PRD.md).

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

`spring-boot:run` starts the app on <http://localhost:8080> with the `dev` profile, which uses an in-memory H2 database (data is lost on restart). A packaged jar does not use `dev` unless you pass `--spring.profiles.active=dev`, so the test accounts and the H2 console below never exist outside dev.

Open <http://localhost:8080/login> to sign in.

### Dev test users

In the `dev` profile only, one user per role is created at startup. They all share this password. It is for local development only and is never created in any other profile.

| Role | Email | Lands on |
|---|---|---|
| Customer | `customer@example.com` | `/` |
| Receptionist | `receptionist@example.com` | `/staff` |
| Housekeeping (V2) | `housekeeping@example.com` | `/` |
| Admin | `admin@example.com` | `/admin` |

Password for all four: `Dev#Password1` (set by `app.dev-seed.password` in `application-dev.properties`).

- Pages other than `/`, `/login`, static files and error pages need sign in. `/staff` is for receptionists and admins, `/admin` for admins only.
- Sessions expire after 30 minutes of inactivity.
- H2 console (dev only, no login): <http://localhost:8080/h2-console> with JDBC URL `jdbc:h2:mem:hoteldb`, user `sa`, empty password.
- Not built yet: registration, password reset, account lockout, and admin user management.

### Configuration

- `application.properties`: settings shared by all profiles, including the hotel details below and the session timeout.
- `application-dev.properties`: H2 database, SQL logging, H2 console, and the dev seed password.
- **Hotel name:** the placeholder "Hotel Name" is set once, in `app.hotel.name` in `application.properties`. The address, phone and email in the footer are the `app.hotel.*` values next to it.

### Look and feel

All styling is in one file, `src/main/resources/static/css/app.css`, with the palette and fonts as CSS variables at the top. Pages share the header and footer in `templates/fragments/layout.html`. To add a photo behind the sign-in card, put an image in `src/main/resources/static/images/` and set `--auth-image: url("/images/your-photo.jpg");` in `app.css`.

If `JAVA_HOME` points to an older JDK, set it to JDK 17 or newer before running the wrapper.
