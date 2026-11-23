# Contributing

## Branches

| Branch | Purpose |
|---|---|
| `main` | Always working. Only receives merges from `develop` when a milestone is stable. |
| `develop` | Integration branch. Finished features are merged here. |
| `feature/<name>` | One branch per feature or component, created from `develop`. |
| `fix/<name>` | Bug fixes, created from `develop`. |

### Feature branches

Named after the PRD sections:

- `feature/project-skeleton`
- `feature/audit-log`
- `feature/user-management`
- `feature/room-inventory`
- `feature/booking`
- `feature/payment`
- `feature/reservation`
- `feature/notifications`

## Workflow

1. Create a branch from `develop`: `git checkout develop && git pull && git checkout -b feature/booking`
2. Make small, focused commits.
3. Push the branch and open a pull request into `develop`.
4. Merge after the checks pass and the code has been reviewed (or self-reviewed if you work alone).
5. When a milestone is stable, open a pull request from `develop` into `main`.

## Commit messages

Use a short prefix, then a plain description in the present tense:

- `feat: add room type creation`
- `fix: reject overlapping booking dates`
- `docs: update PRD section 2.4`
- `test: cover cancellation refund calculation`
- `refactor: move hold expiry into BookingService`
- `chore: update dependencies`

## Code rules

- Follow the layers: Controller → Service → Repository → Model. Controllers never call repositories directly.
- Every service method that changes important data writes an audit entry (see PRD 2.7).
- Money is stored as decimals or integer cents, never floating-point numbers.
- Users, rooms, and room types are deactivated, never deleted.
- Payment records are never edited or deleted. Use a refund or reversal entry.
- Add tests for business rules: overlapping bookings, hold expiry, cancellation refunds, role access.

## Pull request checklist

- [ ] Linked to an issue from `docs/ISSUES.md`
- [ ] Tests added or updated, and passing
- [ ] No secrets, passwords, or API keys in the code
- [ ] PRD updated if behaviour changed
