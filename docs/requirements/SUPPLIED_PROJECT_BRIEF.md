# Project: Build a Production-Grade Audio Conversation Marketplace

Act as a senior software architect, backend engineer, database designer and DevOps engineer.

We are building a complete Android-first, audio-first, one-to-one conversation marketplace inspired by the product experience of Sakhi (https://play.google.com/store/apps/details?id=com.mehphil.sakhi).

I will provide two important references:

1. Sakhi Google Play listing — use it as a product and UX reference for understanding listener discovery, profiles, language preferences, calls and the overall user experience.
2. Conversation Marketplace SRS v1.0 — this is our primary functional and technical requirements document. Treat it as the source of truth for implementation.

**Read the entire SRS before writing any application code.** Do not rely on a partial reading or assume requirements based on the reference application.

## 1. Product overview

We are building a platform where adults can connect with approved listeners for private, one-to-one, paid audio conversations.

There are three major application surfaces:

- Customer Android application.
- Listener Android application experience (initially part of the same role-aware Flutter application).
- Responsive web-based administration console.

The initial market is India, with Hindi/Hinglish as the first language cluster.

The platform must maintain strict boundaries:

- 18+ only.
- Respectful, non-sexual conversations.
- No dating or escorting.
- No direct messaging.
- No external contact exchange.
- No public/group rooms.
- No call recording, transcription or replay.
- No clinical counselling, medical advice or emergency-service claims.

## 2. Technology stack

Use the following stack unless a documented technical limitation requires a change.

Backend:
- Java 21
- Spring Boot 3.5.x
- Maven
- Spring Security
- JWT authentication with refresh-token rotation
- Spring Data JPA / Hibernate
- PostgreSQL
- Flyway database migrations
- Redis
- WebSocket where real-time application events are needed
- OpenAPI / Swagger
- Firebase Cloud Messaging for push notification integration
- Docker and Docker Compose

Testing:
- JUnit 5
- Mockito
- Spring Boot Test
- Testcontainers
- PostgreSQL integration testing
- Redis integration testing

Architecture:
- Modular monolith.
- Clear separation of domain, application, infrastructure and API layers.
- Dependency inversion.
- SOLID principles.
- Transactional consistency.
- Explicit domain boundaries.

Do not introduce microservices prematurely.

## 3. Backend modules

Design the backend around these modules:

1. Identity and Authentication
2. User Management
3. Customer Profiles and Preferences
4. Listener Applications
5. Listener Verification and KYC
6. Listener Training and Assessments
7. Listener Profiles
8. Discovery and Matching
9. Availability and Presence
10. Calling and Session Management
11. RTC Integration
12. Payments
13. Financial Ledger
14. Listener Earnings
15. Payout Management
16. Referral Management
17. Trust and Safety
18. Reporting and Blocking
19. Moderation
20. Support and Dispute Management
21. Administration and RBAC
22. Audit Logging
23. Notifications
24. Analytics

Each module must have clear responsibilities and must not directly manipulate another module's internal data structures.

## 4. Database architecture

PostgreSQL must be the authoritative source of truth.

Redis must only handle appropriate ephemeral workloads, including:

- Online presence.
- Listener availability TTL.
- Matchmaking queues.
- Active-call locks.
- Rate limiting.
- Temporary session coordination.

Design a normalized, production-ready schema.

Include appropriate entities for:

- Users
- Roles and permissions
- Customer profiles
- Customer preferences
- Listener profiles
- Listener applications
- Verification records
- Training modules
- Training assessments
- Availability slots
- Listener presence
- Conversation intents
- Languages and dialects
- Conversation tags
- Listening styles
- Rate configurations
- Sessions
- Session events
- RTC provider events
- Payment transactions
- Financial accounts
- Ledger entries
- Listener earnings
- Payout requests
- Referrals
- Reports
- Blocks
- Moderation cases
- Support tickets
- Consent records
- Admin audit records
- Notifications

Requirements:

- Use UUID identifiers where appropriate.
- Use timestamps consistently.
- Use appropriate foreign keys and database constraints.
- Add indexes for discovery, matching and session queries.
- Use soft deletion only where appropriate.
- Preserve financial and audit history.
- Never store raw payment card information.
- Do not store raw KYC documents in general application storage unless a documented legal requirement demands it.
- Use Flyway for all schema changes.
- Never rely on Hibernate automatic schema creation in production.

Before implementation, produce an ER diagram and explain the important relationships.

## 5. Authentication and authorization

Implement:

- Mobile OTP request.
- OTP verification.
- JWT access tokens.
- Refresh-token rotation.
- Refresh-token revocation.
- Logout.
- Role-based authorization.
- Account-state enforcement.
- Adult age gate.
- Versioned Terms, Privacy Notice and Community Guidelines acceptance.

Roles must include:

- CUSTOMER
- LISTENER_APPLICANT
- LISTENER
- MODERATOR
- FINANCE_OPERATOR
- ADMIN
- SUPER_ADMIN

A user must never be able to elevate their own role.

Privileged administration must support MFA.

Phone numbers must never be exposed through customer/listener profile APIs.

## 6. Listener onboarding

Implement the complete listener application lifecycle:

1. Submit application.
2. Capture required details.
3. Initiate identity and age verification.
4. Store provider reference and verification status.
5. Complete training.
6. Pass scenario-based assessment.
7. Submit voice introduction.
8. Send application for moderation.
9. Approve or reject.
10. Activate listener capabilities.

Only fully approved listeners may become available or receive calls.

Create provider interfaces for KYC rather than coupling the domain to a specific vendor.

## 7. Discovery and matching

Implement listener discovery using:

- Conversation intent.
- Language.
- Dialect/accent.
- Listening style.
- Availability.
- Connection reliability.
- Quality feedback.
- Repeat-user preference.

Exclude listeners who are:

- Unapproved.
- Suspended.
- Offline/unavailable.
- Already in an active call.
- Blocked by either participant.
- Unqualified for the requested intent or language.

Implement a configurable ranking algorithm.

Do not hardcode ranking weights throughout the application.

Provide an Instant Match operation and a proper unavailable state when no eligible listener exists.

## 8. Calling and session management

Implement a server-authoritative session state machine.

States:

REQUESTED
RINGING
ACCEPTED
CONNECTING
ACTIVE
RECONNECTING
COMPLETED
FAILED
CANCELLED
EXPIRED
SETTLED

Enforce valid state transitions.

Requirements:

- Each call has a unique session ID.
- Each RTC token is short-lived.
- The listener must explicitly accept or decline.
- A listener may participate in only one active call.
- Duplicate or stale acceptance events must be rejected.
- Only server-confirmed two-party connection events can start billing.
- Ringing and connection setup are never billable.
- Temporary disconnections must follow a documented reconnect grace policy.
- Either participant can terminate a call.
- Every significant state transition must be auditable.

Create an RTC provider abstraction.

Do not implement low-level WebRTC infrastructure ourselves. Use a managed RTC provider after evaluating vendor capabilities.

Verify webhook signatures and process events idempotently.

Client-side timers must be display-only.

## 9. Financial infrastructure

This is one of the most critical parts of the application.

Design an immutable double-entry financial ledger.

Implement:

- Customer payment transactions.
- Customer usage balance, only if legally and store-policy approved.
- Call charges.
- Listener earnings.
- Platform revenue.
- Refunds.
- Adjustments.
- Payout requests.
- Payout settlement.
- Financial reconciliation.

All financial amounts must use integer paise, never floating-point values.

Financial records must be immutable.

Corrections must be made using reversal or adjustment entries.

Use idempotency keys for:
- Payment webhooks.
- Call settlement.
- Refund operations.
- Payout callbacks.

Never trust the mobile application for:
- Payment success.
- Customer balance.
- Billable duration.
- Call charges.
- Listener earnings.
- Payout eligibility.

**Important compliance gate:** Do not implement a production coin wallet or payment collection flow until the Google Play 1:1 paid-service classification and Indian payment/RBI treatment have received the required written review. Design a replaceable payment adapter so the business model can be changed without rewriting the core application.

## 10. Trust, safety and moderation

Implement:

- Report user.
- Block user.
- Unblock where permitted.
- Report categories and severity.
- Moderation queue.
- Case assignment.
- Resolution notes.
- Warnings.
- Temporary restrictions.
- Call suspension.
- Account suspension.
- Permanent bans.
- Payout holds where justified under documented rules.
- Appeals.

A block must immediately prevent future matching.

Safety actions must take priority over growth and payout incentives.

Do not implement call recording or transcription.

Create a safety escalation mechanism, with the understanding that this platform is not an emergency service or clinical-care provider.

## 11. Administration

Implement secure backend operations for:

- User search.
- Listener approval.
- Verification status.
- Listener rate management.
- Availability management.
- Account restrictions.
- Report management.
- Financial reconciliation.
- Refund review.
- Payout review.
- Referral review.
- Analytics.
- Support management.

Enforce separate permissions for administrators, moderators and finance operators.

Every privileged operation must record:

- Acting administrator.
- Target entity.
- Timestamp.
- Action.
- Before and after values.
- Reason.

Audit records must not be editable through normal application APIs.

## 12. API design

Design REST APIs using consistent naming conventions and versioning.

Use /api/v1 as the initial API prefix.

Implement:

- DTOs for requests and responses.
- Bean Validation.
- Consistent error responses.
- Pagination and sorting.
- Appropriate HTTP status codes.
- Authentication and authorization checks.
- Rate limiting.
- Idempotency where required.
- OpenAPI documentation.

Do not expose JPA entities directly through controllers.

Keep controllers thin and put business logic in application services/domain logic.

## 13. Security and reliability

Implement:

- Secure passwordless authentication.
- OTP throttling and expiry.
- JWT validation.
- Refresh-token rotation.
- Request validation.
- Rate limiting.
- Webhook signature verification.
- Secrets through environment variables.
- Least-privilege access.
- Audit logging.
- Secure file upload validation.
- Protection against IDOR.
- Protection against privilege escalation.
- Database transaction boundaries.
- Concurrency controls.
- Graceful error handling.

Never commit secrets or production credentials.

## 14. Testing requirements

Write meaningful tests, not merely tests that verify the application starts.

Include:

- Unit tests for business rules.
- Repository tests.
- API integration tests.
- Authentication and authorization tests.
- Session state-machine tests.
- Concurrent call acceptance tests.
- Listener availability race-condition tests.
- Duplicate webhook tests.
- Ledger consistency tests.
- Refund idempotency tests.
- Blocking and matching tests.
- Role and permission tests.
- Account deletion tests.

Pay special attention to race conditions in matching, call acceptance and financial settlement.

Use PostgreSQL and Redis integration tests rather than relying exclusively on mocks.

## 15. Development methodology

Follow this process strictly.

### Step 1: Understand before coding

Inspect the complete SRS and create:

- Requirement inventory.
- Functional module breakdown.
- Architecture diagram.
- Database ER diagram.
- Domain relationship explanation.
- API inventory.
- Security model.
- Implementation roadmap.
- List of unresolved business and compliance decisions.

Map every MUST requirement to a backend module and eventual test.

### Step 2: Establish project foundation

Create the Maven project, package structure, Docker Compose configuration, PostgreSQL and Redis integration, Flyway setup, common exception handling, logging and API documentation.

### Step 3: Implement incrementally

Implement one module at a time.

For each module:

1. Explain the module's responsibilities.
2. Define its entities and relationships.
3. Create migrations.
4. Implement domain and application logic.
5. Implement repositories.
6. Implement REST endpoints.
7. Add authorization and validation.
8. Write unit and integration tests.
9. Update API documentation.
10. Verify that existing functionality still works.

Do not move to the next module until the current module passes its tests.

### Step 4: Maintain documentation

Maintain:

- README.md
- ARCHITECTURE.md
- DATABASE.md
- API.md
- SECURITY.md
- IMPLEMENTATION_ROADMAP.md
- REQUIREMENT_TRACEABILITY.md

Document important technical decisions in ADRs.

### Step 5: Backend completion

The backend is complete only when all applicable MUST requirements are implemented, tests pass, APIs are documented and critical concurrency and financial-integrity scenarios are validated.

## 16. Strict implementation instructions

- Do not start Flutter or React development yet.
- Do not generate the entire backend in one enormous response.
- Do not skip requirements because they seem complicated.
- Do not introduce unnecessary abstractions.
- Do not overengineer.
- Do not use mock implementations as production integrations without clearly identifying them.
- External providers must have replaceable interfaces and explicit development adapters.
- Do not invent business rules where the SRS leaves decisions open.
- Record unresolved decisions and explain their technical impact.
- Do not silently change the SRS.
- Do not mark features complete without tests.
- Do not sacrifice financial correctness or security for implementation speed.

## Your first task

Do not write application code immediately.

First, thoroughly analyze the SRS and the reference application.

Then produce:

1. Product and requirement analysis.
2. Complete backend architecture.
3. Module dependency diagram.
4. Database ER diagram.
5. Proposed Maven package structure.
6. API endpoint inventory.
7. Security and authorization design.
8. Call lifecycle and billing architecture.
9. Financial ledger architecture.
10. Development roadmap with milestones and test criteria.
11. List of open business, vendor and compliance decisions.

After presenting this analysis, stop and wait for my approval before starting implementation.

We will build this as a real production-oriented application, not a demonstration project.