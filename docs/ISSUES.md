# Planned Issues

One issue per PRD flow, grouped by milestone in the suggested build order. Create these as GitHub issues with the labels and milestones below.

**Labels:** `V1`, `V2`, `backend`, `frontend`, `payment`, `security`, `bug`, `docs`, `test`

**Milestones:** M0 Setup, M1 Audit, M2 Users, M3 Rooms, M4 Booking, M5 Payment, M6 Reservation, M7 Notifications

PRD references point to [PRD.md](PRD.md).

---

## M0: Setup

- [ ] Create the Spring Boot project skeleton (Maven, Java 17, package `com.hotel.reservation`) `V1` `backend`
- [ ] Configure H2 for development and a profile structure for later databases `V1` `backend`
- [ ] Add common packages: config, exception handling, date and money helpers `V1` `backend`
- [ ] Set up the base page layout and static resources `V1` `frontend`
- [ ] Add base entity fields `created_at`, `updated_at`, `created_by` `V1` `backend`

## M1: Audit Log (PRD 2.7)

- [ ] AuditLog entity and repository `V1` `backend`
- [ ] AuditService used by all other services `V1` `backend`
- [ ] Admin page to view the audit log (read-only) `V1` `backend` `frontend`

## M2: User Management (PRD 2.1)

- [ ] Flow A: Customer registration `V1` `backend` `frontend`
- [ ] Flow A: Login, logout, session expiry, and account lockout after repeated failures `V1` `security`
- [ ] Flow B: Password reset `V1` `backend` `frontend`
- [ ] Flow C: Admin creates a staff account with forced password change `V1` `backend` `frontend`
- [ ] Flow D: Admin searches, edits, and deactivates users `V1` `backend` `frontend`
- [ ] Role-based access control on all endpoints `V1` `security`
- [ ] Rule: admins cannot deactivate their own account `V1` `backend` `test`

## M3: Room & Inventory (PRD 2.2)

- [x] Flow A: Add a room type (with nightly rate) `V1` `backend` `frontend`
- [x] Flow B: Edit and deactivate a room type `V1` `backend` `frontend`
- [x] Flow C: Add a room `V1` `backend` `frontend`
- [ ] Flow D: Edit and deactivate a room, blocked when future reservations exist `V1` `backend` `frontend` (edit and deactivate are done; the reservation check comes with bookings)
- [ ] Flow E: Block a room for a date range `V1` `backend` `frontend`
- [ ] Room statuses: Available, Reserved, Occupied, Cleaning, Out of service `V1` `backend` (Available and Out of service are done)

## M4: Booking (PRD 2.4)

- [x] Search and availability by dates, guests, and rooms `V1` `backend` `frontend` (one room per booking for now)
- [x] Flow A: Customer books a room type with price breakdown `V1` `backend` `frontend` (payment comes in M5)
- [x] Temporary room hold and scheduled release of expired holds `V1` `backend` (an expired hold stops counting in the availability query, so no scheduled job; the row stays pending)
- [x] Double booking prevention under concurrent requests `V1` `backend` `test`
- [ ] Flow B: Staff creates a walk-in or phone booking `V1` `backend` `frontend`
- [ ] Flow C: Modify a booking `V1` `backend` `frontend`
- [x] Flow D: Cancel a booking with the cancellation rule `V1` `backend` `frontend` (the fee is recorded; refunds come with M5)
- [x] Date validation: check-out after check-in, no past dates, maximum stay `V1` `backend` `test`
- [ ] Snapshot rate and cancellation rule on each booking `V1` `backend` (the rate is copied; the cancellation rule is read from settings when cancelling)

## M5: Payment Processing (PRD 2.3)

- [ ] Abstract `PaymentProcessor` and the processor classes (card, PayPal, pay at hotel) `V1` `payment` `backend`
- [ ] Flow A: Online payment at booking via gateway sandbox `V1` `payment`
- [ ] Flow B: Pay at hotel `V1` `payment`
- [ ] Flow C: Deposit and partial payment `V1` `payment`
- [ ] Flow D: Final bill, extra charges, discounts, and invoice at check-out `V1` `payment` `frontend`
- [ ] Flow E: Refund after cancellation `V1` `payment`
- [ ] Flow F: Payment failure, retry, and hold expiry `V1` `payment` `test`
- [ ] Flow G: Admin payment review, manual refund, and void `V1` `payment` `frontend`
- [ ] Idempotency: a duplicate payment request does not charge twice `V1` `payment` `test`
- [ ] Payment records are immutable, corrections via reversal entries `V1` `payment`

## M6: Reservation Management (PRD 2.5)

- [ ] Flow A: Check-in with ID capture and room assignment `V1` `backend` `frontend`
- [ ] Flow B: Check-out and manual room release to Available `V1` `backend` `frontend`
- [ ] Flow C: No-show with cut-off time and charge `V1` `backend`
- [ ] Flow D: Room status board `V1` `backend` `frontend`
- [ ] Flow E: Guest records with stay history and preferences `V1` `backend` `frontend`

## M7: Notifications (PRD, decision pending)

- [ ] Registration verification email `V1` `backend`
- [ ] Booking confirmation and cancellation emails `V1` `backend`
- [ ] Invoice email `V1` `backend`

> Notifications may move to V2. If they do, replace these with on-screen confirmations and printable invoices, and update the PRD.

## V2 backlog

- [ ] Housekeeping: cleaning tasks, maintenance tickets, housekeeping board (PRD 2.6) `V2`
- [ ] Reports and analytics `V2`
- [ ] Reviews and feedback `V2`
- [ ] Seasonal pricing and promo codes `V2`
- [ ] SMS notifications `V2`

## Non-functional checks (PRD 3)

- [ ] Search responds within 3 seconds for 95% of requests `V1` `test`
- [ ] Passwords hashed with bcrypt, HTTPS enforced, protection against SQL injection, XSS, and CSRF `V1` `security`
- [ ] Responsive layout on desktop, tablet, and mobile `V1` `frontend`
- [ ] A customer can complete a booking in no more than 5 steps `V1` `frontend`
