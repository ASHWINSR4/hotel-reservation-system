# Hotel Reservation System

A hotel room reservation system built with Java and Spring Boot. Guests search, book, and pay for rooms. Hotel staff manage bookings, check-in and check-out, billing, and room inventory. The application is designed with Object-Oriented Programming principles: Encapsulation, Inheritance, Polymorphism, Abstraction, and Composition.

> **Status:** project skeleton, sign in, the audit log and room inventory are in place; other features are not started. The full requirements are in [`docs/PRD.md`](docs/PRD.md).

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
| Database | H2 (in memory) for development and tests, MySQL 8 in the `local` profile; schema managed by Flyway |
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

`spring-boot:run` starts the app on <http://localhost:8080> with the `dev` profile, which uses an in-memory H2 database (data is lost on restart). IntelliJ's Run button does not do this: set **Active profiles** to `dev` in the run configuration. A packaged jar does not use `dev` unless you pass `--spring.profiles.active=dev`, so the test accounts and the H2 console below never exist outside dev.

Open <http://localhost:8080/login> to sign in, or <http://localhost:8080/register> to create a customer account.

### Running the app on Windows

- **Start the app in only one way at a time:** a script, an IntelliJ run configuration or a Maven command. They all use port 8080, so a second start fails with "Port 8080 was already in use".
- **Never combine the `dev` and `local` profiles.** `dev` uses the in-memory H2 database; `local` uses MySQL and needs the setup in the next section.
- For MySQL, pick a `local` option below. A plain `mvnw spring-boot:run` starts `dev`.

#### Scripts

PowerShell may block scripts at first. Allow your own local scripts once:

```
Set-ExecutionPolicy -Scope CurrentUser RemoteSigned
```

Then, from the project root, run one of:

```
.\run-dev.ps1      # dev profile
.\run-local.ps1    # local profile
```

Each script first force-stops **any** process listening on port 8080, whether or not it is this app, says what it stopped, and then starts the app. This also means running one script ends an app started by the other, or from IntelliJ. A force stop skips graceful shutdown. Press `Ctrl+C` to stop the app.

#### IntelliJ IDEA

The `.run` folder holds two shared run configurations. Choose **HotelReservation (local)** or **HotelReservation (dev)** in the run configuration list at the top of the window, then press Run. Each sets its own active profile and runs from the project root.

- Stop the app with the red stop button before starting it another way. Press it once and wait: requests in progress get up to 10 seconds to finish. Pressing it again may kill the app at once.
- IntelliJ does not free port 8080. If it is taken, stop the other app first.
- Use these two configurations, not one IntelliJ generated itself (such as `HotelReservationApplication`), which may have no profile set.
- They are Spring Boot run configurations, which need IntelliJ IDEA with Spring support (an Ultimate subscription).

### Run with MySQL (`local` profile)

You need a MySQL 8 server on `localhost:3306` with a database `hotel_db` and a user `hotel_app` that has all privileges on that database (Flyway creates the tables).

1. In the project root, copy the example file:

   ```
   cp application-local.properties.example application-local.properties        # macOS / Linux / Git Bash
   Copy-Item application-local.properties.example application-local.properties  # Windows PowerShell
   ```

2. In `application-local.properties`, replace the first `CHANGE_ME` with the password of `hotel_app`, and set the staff account settings described below. This file is git-ignored. Never put the password in the example file or any other committed file.
3. Start the app from the project root:

   ```
   ./mvnw spring-boot:run -Dspring-boot.run.profiles=local        # macOS / Linux / Git Bash
   .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"  # Windows PowerShell
   ```

   In IntelliJ, set **Active profiles** to `local` in the run configuration and keep the working directory at the project root.

- Use `local` on its own, not together with `dev`.
- The `local` profile creates no dev test users. Register customers at `/register`; staff accounts come from the settings below.
- No email is sent and reset links are not logged, so password reset cannot be completed in this profile yet.
- Startup fails if `application-local.properties` is missing.

### First admin and receptionist (`local` profile)

At startup the `local` profile creates staff accounts from these settings in `application-local.properties`:

| Setting | Used for |
|---|---|
| `app.bootstrap.admin.email`, `app.bootstrap.admin.password` | The first `ADMIN`. Created only if no admin account exists at all, including deactivated ones. |
| `app.bootstrap.receptionist.email`, `app.bootstrap.receptionist.password` | One `RECEPTIONIST`. Created only if no account has this email. |

- Passwords follow the register page rules: 8 to 72 characters with an uppercase letter, a lowercase letter and a number. The `CHANGE_ME` placeholder is refused.
- An existing account is never changed: its password, role and status stay as they are. Editing a password here later does not reset it.
- If a setting is missing or invalid, or the email belongs to an account with another role, a warning is logged, that account is skipped and the app still starts.
- Passwords are stored as BCrypt hashes and are never logged.
- Changing the receptionist email creates another receptionist at the next start.

### Database migrations

Flyway creates and updates the schema in every profile and in tests, using the scripts in `src/main/resources/db/migration`. Hibernate only validates that the entities match (`spring.jpa.hibernate.ddl-auto=validate`).

- To change the schema, add a new file such as `V2__add_room_tables.sql`. Never edit a migration that has already run.
- Write SQL that works on both MySQL 8 and H2, because tests and `dev` run on H2.
- `src/test/resources/db/migration` holds tables needed only by tests.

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
- Not built yet: email verification, account lockout, and admin user management.

### Register, forgot password and reset

- **Register** (`/register`): name, email, phone, password and confirm password. The email must be unique (letter case is ignored). Passwords need 8 to 72 characters with an uppercase letter, a lowercase letter and a number. New accounts are `CUSTOMER` and active straight away, and the form cannot choose a role.
- **Forgot password** (`/forgot-password`): always shows the same message, whether or not the email has an account, and sends nothing for unknown or deactivated accounts.
- **Reset** (`/reset-password?token=...`): links work once, expire after `app.password-reset.token-ttl` (30 minutes), and a new request replaces the earlier link. Only a SHA-256 hash of the token is stored.
- **In the dev profile no email is sent.** The reset link is written to the console log, on a line starting `DEV ONLY: password reset link for ...`. Copy it into the browser. Outside dev the link is never logged, and nothing is sent until the email service (`feature/notifications`) exists.
- `app.public-url` (default `http://localhost:8080`) is the address used to build the link.

### Audit log

Admins see the log at `/admin/audit` (also linked from `/admin`), newest first, 20 entries per page, in the hotel's time zone. Receptionists and customers get a 403.

- Recorded today: successful sign-in, failed sign-in, customer registration and password reset requested.
- The log is append-only: the application has no way to edit or delete an entry.
- Services add entries with `AuditService.record(...)`. Pass a short fixed description, and never passwords, hashes, tokens or card data. Text that looks like one of these is masked, but that is only a safety net.
- A typed sign-in name or reset address that is not shaped like an email is not stored.

### Booking

Customers search from the home page, review, and book at `/bookings/search`. They see their own bookings and cancel them at `/bookings`. Receptionists and admins get a read-only list at `/staff/bookings`. A guest books a room type, and the room number is assigned at check-in, later.

- **Rules:** check-in today or later, check-out after check-in, at most 30 nights (`app.booking.max-nights`), and guests up to what the room type sleeps.
- **Availability:** active rooms that are Available, minus bookings that overlap the dates. A guest leaving the day another arrives does not overlap. Booking locks the room type's row, so two guests cannot take the last room.
- **Holds:** a new booking is Pending and holds its room for `app.booking.hold-minutes` (30). After that it stops counting. Payment will confirm it later, through `BookingService.confirm`; there is no screen for that yet.
- **Cancellation:** free until 24 hours before check-in at `app.booking.checkin-time` (14:00 hotel time). After that the fee is one night's rate. The fee is recorded on the booking; nothing is charged or refunded yet.
- **Audit:** bookings created, confirmed and cancelled are written to the audit log.

### Rooms and room types

Admins manage them at `/admin/room-types` and `/admin/rooms` (linked from `/admin`): add, edit, deactivate and reactivate, and mark a room out of service. Receptionists get a read-only list at `/staff/rooms`. Customers get a 403.

- Nothing is ever deleted. A room type cannot be deactivated while it has active rooms.
- Names and room numbers are unique, ignoring letter case. The nightly rate must be more than 0.
- Every change is written to the audit log.
- The `dev` profile seeds three room types (Standard, Deluxe, Suite) and nine rooms. No other profile seeds anything.

### Configuration

- `application.properties`: settings shared by all profiles, including the hotel details below and the session timeout.
- `application-dev.properties`: H2 database, SQL logging, H2 console, and the dev seed password.
- `application-local.properties` (project root, git-ignored): MySQL URL, username and password for the `local` profile. Start from `application-local.properties.example`.
- **Hotel details:** the name ("GR PLAZA"), phone and email are set once, in `app.hotel.*` in `application.properties`. The header and footer read them from there, and no template repeats them. The address is still a placeholder.

### Look and feel

All styling is in one file, `src/main/resources/static/css/app.css`, with the palette and fonts as CSS variables at the top. Pages share the header and footer in `templates/fragments/layout.html`. To add a photo behind the sign-in card, put an image in `src/main/resources/static/images/` and set `--auth-image: url("/images/your-photo.jpg");` in `app.css`.

If `JAVA_HOME` points to an older JDK, set it to JDK 17 or newer before running the wrapper.
