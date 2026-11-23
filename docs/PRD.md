# Hotel Room Reservation System: PRD

> Working copy lives in Notion. This file is a snapshot kept next to the code.

## 1 Introduction

### 1.1 Purpose

This document defines the requirements for the **Hotel Reservation App**, which lets guests search, book, pay for, and manage hotel rooms, and lets hotel staff manage reservations, rooms, and billing. It covers the functional requirements, non-functional requirements, and system architecture.

### 1.2 Scope

**In scope (V1)**

- User accounts and role-based access (customer, receptionist, admin)
- Room types and room inventory management
- Room search, availability, booking, modification, and cancellation
- Payment processing with multiple payment methods, deposits, receipts, and refunds
- Reservation management: check-in, room assignment, check-out, no-show
- Audit log

**Out of scope for V1 (planned later)**

- Housekeeping and maintenance management (V2)
- Reports and analytics, reviews, seasonal pricing and promo codes, SMS notifications (V2)
- Multi-property, loyalty points, channel manager integration, group bookings (V3)

### 1.3 Design Constraints

The application shall be designed using Object-Oriented Programming principles: Encapsulation, Inheritance, Polymorphism, Abstraction, and Composition.

### 1.4 User Roles

Each user has one account and exactly one role.

| Role | Description | Account required | Account created by | Key permissions |
| --- | --- | --- | --- | --- |
| **Customer (Guest)** | Person who searches for and books rooms | Yes (registered) | Self-registration | Search rooms, create and manage own bookings, make payments, view own booking history, edit own profile |
| **Receptionist (Front Desk)** | Hotel staff handling day-to-day guest operations | Yes | Admin | Create walk-in and phone bookings, search and modify any booking or reservation, check-in and check-out, assign rooms, add charges, take payments, process cancellation refunds, apply discounts (permission required), view guest records |
| **Housekeeping** *(V2)* | Staff who clean and maintain rooms | Yes | Admin | View assigned cleaning tasks, update room status, report maintenance issues |
| **Admin / Manager** | Hotel manager with full control | Yes | System setup or another Admin | Manage room types, rooms, rates, and the cancellation rule; create and manage staff accounts and roles; block rooms; issue manual refunds and void payments; view the audit log |

## 2. Functional Requirements

**Scope note:** V1 covers sections 2.1 to 2.5 and 2.7. Housekeeping (2.6) is V2. Search and Availability is part of Booking (2.4).

**Key decisions used throughout:**

- Guests book a **room type**. The specific room number is assigned at check-in (see 2.5).
- The **nightly rate** is stored on the room type (2.2).
- The **cancellation rule** is defined in Booking (2.4): free cancellation until 24 hours before check-in, after which one night is charged.
- The **room hold** is owned by Booking (2.4). Payment only reacts to it.

---

### 2.1 User Management

**Roles:** Customer, Receptionist, Housekeeping *(V2)*, Admin. Each user has one account and one role. Access to features is controlled by role.

**Flow A: Customer registration and login**

1. Customer opens the app and clicks **Register**.
2. Enters name, email, phone, and password.
3. System validates the input (unique email, password strength).
4. System creates the account with the Customer role and sends a verification email.
5. Customer verifies the email and logs in.
6. System redirects to the home or search page.
7. After repeated failed login attempts, the system temporarily locks the account.
8. User can **Log out** at any time, and sessions expire after a period of inactivity.

**Flow B: Password reset**

1. User clicks **Forgot password** and enters their email.
2. System sends a reset link that expires after a set time.
3. User sets a new password and logs in.

**Flow C: Admin creates a staff account**

1. Admin goes to **Users → Add user**.
2. Enters name and email, and selects a role (Receptionist, Housekeeping, Admin).
3. System creates the account and sends a temporary password or invite link.
4. Staff member logs in and is forced to change the password.

**Flow D: Admin manages users**

1. Admin searches the user list.
2. Opens a user, then edits the role or details, or deactivates the account.
3. System writes the change to the audit log (see 2.7).

**Rules**

- Email is unique per account.
- Accounts are deactivated, never hard-deleted, so history is preserved.
- Admins cannot deactivate their own account.

---

### 2.2 Room & Inventory

**Flow A: Add a room type**

1. Admin goes to **Rooms → Room types → Add**.
2. Enters name (for example Deluxe), capacity, bed type, **nightly rate**, amenities, description, and photos.
3. System validates and saves it.

**Flow B: Edit or deactivate a room type**

1. Admin opens a room type and edits its details, including the nightly rate.
2. To remove it, admin clicks **Deactivate**.
3. System blocks deactivation if the type has rooms with future bookings. Otherwise it marks the type inactive.
4. Rate changes apply to new bookings only. Existing bookings keep the rate they were made with.

**Flow C: Add a room**

1. Admin goes to **Rooms → Add room**.
2. Enters room number, floor, and room type.
3. System checks the room number is unique and saves it with status **Available**.

**Flow D: Edit or deactivate a room**

1. Admin opens a room and edits details.
2. To remove a room, admin clicks **Deactivate**.
3. If the room has future reservations, the system blocks deactivation and shows them. Otherwise it marks the room inactive.

**Flow E: Block a room for maintenance**

1. Admin or receptionist selects a room and a date range, then chooses **Block**.
2. System checks for conflicting reservations.
3. If none, the system saves a block for that date range. The room is unavailable only on those dates and is removed from search results for them.

**Room statuses:** Available, Reserved, Occupied, Cleaning, Out of service.

---

### 2.3 Payment Processing

**Supported payment methods**

- Credit/Debit Card
- PayPal
- Pay at Hotel
- A local or regional method where applicable (for example UPI in India)

An abstract class shall manage the payment methods, so new methods can be added without changing the booking flow.

**Flow A: Online payment at booking (customer)**

1. Customer reviews the booking and sees the total (nightly rate, taxes, fees).
2. Customer chooses a payment method.
3. The room is already held by the booking (see 2.4, Flow A) for the hold period.
4. Customer enters payment details on the payment gateway's secure form. The system never stores raw card numbers.
5. Gateway processes the payment and returns the result.
6. On success, the system records the payment, confirms the booking, generates the receipt, and sends a confirmation email.
7. On failure, the system shows the reason and lets the customer retry or choose another method.
8. If the hold expires, the system releases the room and cancels the pending booking.

**Flow B: Pay at hotel**

1. Customer selects **Pay at hotel**.
2. System confirms the booking with payment status **Unpaid** (or **Deposit paid** if a deposit is required).
3. At check-out, the receptionist collects payment (see Flow D).

**Flow C: Deposit or prepayment**

1. System calculates the deposit (for example, the first night or a percentage).
2. Customer pays the deposit online.
3. System records status **Partially paid** and shows the balance due.
4. Balance is paid at check-in or check-out.

**Flow D: Staff takes payment and issues the final bill (check-out)**

1. Receptionist opens the reservation at check-out (see 2.5, Flow B).
2. System shows the bill: room charges, extra charges (room service, minibar, laundry), taxes, and discounts.
3. Receptionist can add a charge or apply a discount (permission required).
4. System shows the balance due after deposits and payments already made.
5. Receptionist records the payment (cash, card, or wallet).
6. System marks the bill **Paid** and generates the invoice and receipt.
7. System emails or prints the invoice for the guest.

**Flow E: Refund after cancellation**

1. Customer or staff cancels a booking.
2. System calculates the refund from the cancellation rule (2.4, Flow D) and shows it.
3. User confirms.
4. System sends the refund request to the gateway (or marks a cash refund for staff to hand over).
5. System records the refund against the original payment, updates the status to **Refunded** or **Partially refunded**, and notifies the customer.

**Flow F: Payment failure and retry**

1. Gateway returns a decline or error.
2. System keeps the booking in **Pending** while the hold is active.
3. Customer retries or switches method.
4. After the hold expires, the booking is cancelled automatically.

**Flow G: Admin or finance review**

1. Admin opens **Payments**.
2. Filters by date, status, or booking reference.
3. Views details, receipts, and refunds.
4. Can issue a manual refund or void a payment (with a reason). Every action is written to the audit log.

**Payment Rules**

- The system shall track payment status: Pending, Paid, Failed, Partially paid, Refunded, Partially refunded.
- The system shall never edit or delete payment records. Corrections are made with a refund or reversal entry.
- The system shall use a third-party payment gateway (for example Stripe or PayHere) so card data never touches its servers.
- The system shall ensure a payment request submitted twice (for example, a double click) does not charge twice.
- The system shall link each payment to exactly one booking and show paid and outstanding amounts on every booking.
- **V1 assumption:** a single currency, and sandbox or test mode for payments if this is a project.

---

### 2.4 Booking (includes Search & Availability)

**Flow A: Customer books a room**

1. Customer enters check-in, check-out, guests, and number of rooms, then clicks **Search**.
2. System shows available room types with prices (rooms blocked or already reserved on those dates are excluded).
3. Customer selects a room type and views details and the cancellation rule.
4. Customer enters guest details and special requests.
5. System shows a review page with the price breakdown (nightly rate, taxes, fees, total).
6. Customer confirms, and the system **holds the room** for a few minutes.
7. Customer pays (see 2.3, Flow A).
8. On success, the system confirms the booking, generates a booking reference, and sends a confirmation email.
9. If payment fails or the hold times out, the system releases the hold and tells the customer.

**Flow B: Staff creates a walk-in or phone booking**

1. Receptionist goes to **New booking**.
2. Enters dates and guest count, and the system shows available room types.
3. Selects a room type and enters guest details (or finds an existing guest).
4. Takes payment (see 2.3) or marks it as pay at hotel.
5. System creates the booking and issues the reference.

**Flow C: Modify a booking**

1. Customer or staff opens the booking.
2. Clicks **Modify** and changes dates or room type.
3. System checks availability and recalculates the price.
4. User confirms, pays or is refunded any difference (see 2.3), and receives an updated confirmation.

**Flow D: Cancel a booking**

1. Customer or staff opens the booking and clicks **Cancel**.
2. System applies the **cancellation rule**: free cancellation until 24 hours before check-in, after which one night is charged. It shows the refund amount.
3. User confirms.
4. System sets the status to **Cancelled**, frees the room, processes the refund (see 2.3, Flow E), and sends a cancellation email.

**Rules**

- The system shall prevent double booking: two guests can never hold the same room for overlapping dates, even under concurrent requests.
- Check-out must be after check-in, past dates are not allowed, and there is a maximum stay length.
- **Booking statuses:** Pending → Confirmed → Cancelled / No-show. (After check-in, the reservation takes over, see 2.5.)

---

### 2.5 Reservation Management

A confirmed booking becomes a **reservation**, which the staff manage from arrival to departure.

**Reservation statuses:** Confirmed → Checked-in → Checked-out, plus No-show.

**Flow A: Check-in**

1. Receptionist searches for the reservation by name or booking reference.
2. System shows the booking details and payment status.
3. Receptionist records the guest's ID and any missing details.
4. System suggests available rooms of the booked room type, and the receptionist assigns a specific room number.
5. If a deposit or payment is due, it is collected (see 2.3).
6. System sets the reservation to **Checked-in** and the room to **Occupied**.

**Flow B: Check-out**

1. Receptionist opens the checked-in reservation.
2. System generates the final bill and the receptionist completes payment (see 2.3, Flow D).
3. System sets the reservation to **Checked-out** and the room to **Cleaning**.
4. In V2, a housekeeping task is created automatically (see 2.6). In V1, the receptionist sets the room to **Available** manually.

**Flow C: No-show**

1. After the check-in cut-off time passes without arrival, the system flags the reservation.
2. Receptionist confirms the no-show.
3. System sets the status to **No-show**, applies the no-show charge from the policy, and releases the room.

**Flow D: Room status board**

1. Receptionist or admin opens the **Room board**.
2. Sees every room as Available, Reserved, Occupied, Cleaning, or Out of service.
3. Can filter by date, floor, or room type and open a room's current reservation.

**Flow E: View guest records**

1. Receptionist opens a guest profile.
2. Sees stay history and preferences (for example quiet room, ground floor).

---

### 2.6 Housekeeping *(V2)*

**Flow A: Cleaning task after check-out**

1. Receptionist checks out a guest (see 2.5, Flow B).
2. System sets the room to **Cleaning** and creates a cleaning task.
3. Housekeeping staff see the task in their list.
4. Staff start the task and then mark it **Done**.
5. System sets the room to **Available**.

**Flow B: Report a maintenance issue**

1. Housekeeping staff find a problem (for example a broken AC).
2. They select the room, describe the issue, and optionally add a photo.
3. System creates a maintenance ticket and notifies the Admin.
4. Admin may block the room (see 2.2, Flow E).
5. When fixed, the Admin closes the ticket and the room returns to **Available**.

**Flow C: Admin oversight**

1. Admin or receptionist opens the **Housekeeping board**.
2. Sees tasks by status (Pending, In progress, Done) and by room.
3. Can reassign or prioritise tasks, for example a room needed for an early check-in.

---

### 2.7 Audit Log

- The system shall record who did what and when for key actions: user and role changes, room and rate changes, booking changes and cancellations, check-in and check-out, discounts, refunds, and voids.
- Each entry stores the user, action, affected record, and timestamp.
- Audit log entries are read-only. They can be viewed by Admins but never edited or deleted.

---

### Cross-component dependencies

- Booking depends on Room & Inventory (available room types, rates, and blocks) and on Payment Processing.
- Reservation depends on Booking (confirmed bookings) and Payment Processing (final bill).
- Housekeeping depends on Reservation check-out events and updates room status in Room & Inventory.
- Every flow depends on User Management for roles and permissions.
- Every component writes to the Audit Log.

---

## 3. Non-Functional Requirements

### 3.1 Performance

- The system shall return room search results within 3 seconds for 95% of requests.
- The system shall complete a booking confirmation within 5 seconds, excluding payment gateway time.
- The system shall support at least 500 concurrent users without degradation.

### 3.2 Security

- The system shall store passwords using strong one-way hashing (for example bcrypt).
- The system shall encrypt all data in transit using HTTPS/TLS.
- The system shall not store card details. Payments shall go through a third-party gateway.
- The system shall enforce role-based access control so users can access only the features permitted for their role.
- The system shall lock an account temporarily after repeated failed login attempts.
- The system shall expire user sessions after a period of inactivity.
- The system shall protect against common attacks (SQL injection, XSS, CSRF).

### 3.3 Reliability and Availability

- The system shall be available 99.5% of the time, excluding planned maintenance.
- The system shall prevent double booking, so two guests never hold the same room for overlapping dates, even under concurrent requests.
- The system shall handle payment failures and timeouts without leaving rooms locked or bookings in an inconsistent state.
- The system shall take automated daily backups and be able to restore from them.

### 3.4 Scalability

- The system shall be able to scale to more rooms, more users, and (in later versions) multiple hotels without a redesign.
- The system shall allow new payment methods to be added without changing the booking flow (see the abstract payment class in 2.3).

### 3.5 Usability

- The system shall provide a responsive interface that works on desktop, tablet, and mobile.
- The system shall allow a customer to complete a booking in no more than 5 steps.
- The system shall show clear error messages and validation feedback.
- The system shall allow a new receptionist to perform core tasks (booking, check-in, check-out) with minimal training.

### 3.6 Data Integrity and Auditability

- The system shall validate all inputs (dates, guest counts, payment amounts).
- The system shall record an audit log of key actions (who changed what, and when).
- The system shall never delete payment or booking records. It shall mark them cancelled, refunded, or inactive instead.
- The system shall display all dates and times in a consistent time zone, with the hotel's local time used for check-in and check-out.

### 3.7 Maintainability

- The system shall follow a modular architecture, with one module per component (User, Room, Booking, Payment, and so on).
- The system shall have documented APIs and code documentation.
- The system shall log errors so issues can be diagnosed.

### 3.8 Compatibility and Compliance

- The system shall support current versions of Chrome, Firefox, Safari, and Edge.
- The system shall comply with applicable data protection rules for guest personal data and shall collect only the data it needs.
- The system shall follow the payment gateway's security requirements (PCI compliance is handled by the gateway).

## 4. System Architecture Overview

### 4.1 Architecture Style

The system uses a **layered, modular architecture**. Each functional component (User, Room, Booking, Reservation, Payment, Housekeeping) is its own module. The UI never accesses the database directly. It calls a service, and the service uses the domain models and repositories.

```txt
┌──────────────────────────────────────────────────────┐
│ Presentation Layer                                    │
│  Customer UI  |  Staff UI (Receptionist, Admin)       │
├──────────────────────────────────────────────────────┤
│ Service Layer (business logic)                        │
│  UserService  RoomService  BookingService             │
│  ReservationService  PaymentService  AuditService     │
│  HousekeepingService (V2)  NotificationService        │
├──────────────────────────────────────────────────────┤
│ Domain Layer (models)                                 │
│  UserProfile  Role  RoomType  Room  RoomBlock         │
│  Booking  Reservation  Payment  Invoice  Charge       │
│  AuditLog  HousekeepingTask (V2)                      │
├──────────────────────────────────────────────────────┤
│ Payments (abstraction)                                │
│  PaymentProcessor ← Card | PayPal | PayAtHotel        │
├──────────────────────────────────────────────────────┤
│ Data Layer                                            │
│  Repositories  →  Database                            │
└──────────────────────────────────────────────────────┘
        External: Payment Gateway  |  Email Service
```

### 4.2 Class Design

1. **UserProfile** → Manages user information (name, email, phone, status).
2. **Role** → Defines Customer, Receptionist, Housekeeping, and Admin, and controls access.
3. **RoomType** → Defines a type of room (capacity, bed type, amenities, nightly rate).
4. **Room** → Represents a physical room (number, floor, room type, status).
5. **RoomBlock** → Records a date range when a room is out of service.
6. **Booking** → Manages a guest's request for a room type and dates, and its status (Pending, Confirmed, Cancelled, No-show).
7. **Reservation** → Manages the confirmed stay: room assignment, check-in, and check-out.
8. **PaymentProcessor** (Abstract Class) → Defines the payment structure (`pay`, `refund`).
9. **CreditCardPayment, PayPalPayment, PayAtHotelPayment** → Handle the specific payment methods.
10. **Payment** → A permanent record of each payment or refund, linked to one booking.
11. **Charge / Invoice** → Extra charges during the stay and the final bill with receipt.
12. **AuditLog** → Records who changed what and when (read-only).
13. **HousekeepingTask** *(V2)* → Cleaning and maintenance tasks.

### 4.3 Service Classes

| Service | Responsibility |
| --- | --- |
| **UserService** | Registration, login, password reset, staff accounts, role checks |
| **RoomService** | Room type and room CRUD, blocks, room status |
| **BookingService** | Search and availability, create, modify, and cancel bookings, room hold, cancellation rule |
| **ReservationService** | Check-in, room assignment, check-out, no-show, room board |
| **PaymentService** | Chooses the right PaymentProcessor, records payments, deposits, refunds, invoices |
| **NotificationService** | Confirmation, cancellation, and invoice emails |
| **AuditService** | Writes audit entries for key actions |
| **HousekeepingService** *(V2)* | Cleaning tasks and maintenance tickets |

Booking and payment are separate services. `BookingService` decides whether a room can be booked, and `PaymentService` handles the money. This keeps each service small and easy to test.

### 4.4 Payment Design

`PaymentService` talks only to the abstract `PaymentProcessor`. It never needs to know which method the guest chose.

```txt
PaymentProcessor (abstract)
  ├── CreditCardPayment
  ├── PayPalPayment
  └── PayAtHotelPayment
```

Adding a new method later means adding one class and changing nothing in `BookingService` or `PaymentService`. Card details are entered on the payment gateway's secure form and never reach our servers.

### 4.5 Main Data Entities and Relationships

```txt
UserProfile ── has ──> Role
UserProfile ── makes ──> Booking
RoomType ── has many ──> Room
Room ── may have ──> RoomBlock
Booking ── is for ──> RoomType
Booking ── becomes ──> Reservation ── assigned ──> Room
Booking ── has many ──> Payment
Reservation ── has many ──> Charge ── billed on ──> Invoice
Any key action ── writes ──> AuditLog
```

### 4.6 Key Design Decisions

- **Book a room type, assign the room at check-in.** Guests choose a room type. The receptionist assigns the actual room number at check-in.
- **Double booking prevention.** Availability is checked and the booking created inside one database transaction, so two simultaneous requests cannot take the same room.
- **Temporary room hold.** A Pending booking holds the room for a few minutes. If payment fails or times out, a scheduled job releases it.
- **Payment records are permanent.** Payments are never edited or deleted. Corrections use refund or reversal entries.
- **Soft delete.** Users, rooms, and room types are deactivated, never deleted, so history and reports stay intact.
- **Rates and policy are snapshotted.** A booking keeps the rate and cancellation rule it was made with, even if an admin changes them later.
- **Money handling.** Amounts are stored as decimals or integer cents, never floating-point numbers.
- **Role-based access.** Every service call checks the user's role before acting.

### 4.7 External Integrations

| System | Purpose |
| --- | --- |
| Payment gateway (for example Stripe or PayHere, sandbox mode for a project) | Card and wallet payments and refunds |
| Email service | Verification, confirmations, invoices |

### 4.8 How a Booking Flows Through the System

1. The customer searches. `BookingService` checks `Room` and `RoomBlock` data for free room types.
2. The customer confirms. `BookingService` creates a **Pending** booking and holds the room.
3. `PaymentService` calls the chosen `PaymentProcessor` and records the `Payment`.
4. On success, `BookingService` sets the booking to **Confirmed**, `NotificationService` sends the email, and `AuditService` logs it.
5. On arrival, `ReservationService` assigns a room and sets the reservation to **Checked-in**.
6. At check-out, `PaymentService` creates the final `Invoice`, and `ReservationService` sets the room to **Cleaning** (V2 creates a `HousekeepingTask`).

### 4.9 Technology Stack *(to be decided)*

| Layer | Options |
| --- | --- |
| Frontend | React, Angular, or plain HTML/CSS/JS |
| Backend | Java (Spring Boot) |
| Database | PostgreSQL or MySQL (SQLite for a small project) |
| Payments | Gateway sandbox |
| Email | SMTP or an email API |
