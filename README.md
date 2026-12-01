# FreightLoom Backend

Multi-tenant load-management backend built with Java 21, Spring Boot 4, PostgreSQL, Flyway, and stateless JWT authentication.

## Tenant and identity model

## Swagger / OpenAPI

With the backend running, open Swagger UI at
`http://localhost:8080/swagger-ui/index.html`. The OpenAPI document is available
at `http://localhost:8080/v3/api-docs`. Swagger UI and the schema endpoints are
public; protected API operations still require a valid Supabase access token.
Use **Authorize** in Swagger UI and enter the access token to try them.

Company-scoped requests use the token's `company_id` claim when present;
otherwise include the `X-Company-Id` header for the company you belong to.
Signup is public. Company creation and join requests require a bearer token
but do not require a company header.

Anyone can create an account with `POST /api/v1/auth/signup`; signup does not
create a company or membership. The backend calls Supabase Auth using the
configured project URL and publishable/anon key, then creates the local user
from the identity returned by Supabase. Passwords are sent only to Supabase
Auth and are never stored locally. Configure email confirmation in Supabase.
If confirmation is enabled, the user must confirm their email and log in
through Supabase before using protected endpoints.

After logging in, a user can create a company with `POST /api/v1/companies`;
the creator becomes its active `COMPANY_ADMIN`. A logged-in user can request
to join an existing company as a `DRIVER` or `DISPATCHER` with
`POST /api/v1/company-memberships/join`. The request returns `202 Accepted`
and remains pending until an active company administrator approves it through
`PATCH /api/v1/company-memberships/{membershipId}/activate`.

Signup request example (no bearer token is needed):

```http
POST /api/v1/auth/signup
Content-Type: application/json
```

```json
{
  "email": "driver@example.com",
  "password": "a-strong-password",
  "firstName": "Casey",
  "lastName": "Driver"
}
```

Sign in with the confirmed account to receive Supabase session tokens (no
bearer token is needed):

```http
POST /api/v1/auth/signin
Content-Type: application/json
```

```json
{
  "email": "driver@example.com",
  "password": "a-strong-password"
}
```

The response includes `accessToken`, `refreshToken`, `expiresIn`, `tokenType`,
and the local user profile. Use the access token as a bearer token for protected
requests. A successful sign-in with a confirmed email also activates an
`INVITED` local account.

If Supabase email confirmation is disabled, the signup response may contain an
`accessToken`; otherwise confirm the email and sign in through Supabase to
obtain one. Signup response `companyId`, `role`, and `membershipStatus` are
`null` until the user creates or joins a company.
The new local account starts with `accountStatus: "INVITED"`. After confirming
the email, signing in through `POST /api/v1/auth/signin` changes it to `ACTIVE`
only if Supabase reports that the email is confirmed.

```http
POST /api/v1/auth/signin
Authorization: Bearer <access_token>
```

Company creation and join requests are available after activation.

After signing in, a company owner can create a company:

```http
POST /api/v1/companies
Authorization: Bearer <access_token>
Content-Type: application/json
```
```json
{
  "legalName": "Haul Co.",
  "displayName": "Haul Co.",
  "taxIdentifier": "TAX-123",
  "email": "office@haulco.example",
  "phone": "+15551234567",
  "website": "https://haulco.example",
  "addressLine1": "10 Freight Way",
  "city": "Oakland",
  "stateProvince": "California",
  "postalCode": "94607",
  "countryCode": "US",
  "timeZone": "America/Los_Angeles"
}
```

`legalName`, `displayName`, company `email`, `phone`, `addressLine1`, `city`,
`stateProvince`, `postalCode`, `countryCode`, and `timeZone` are required.
`taxIdentifier`, `website`, and `addressLine2` are optional.

An authenticated driver or dispatcher requests membership using the company
UUID returned by company creation or shared by the company:

```http
POST /api/v1/company-memberships/join
Authorization: Bearer <access_token>
Content-Type: application/json
```
```json
{
  "companyId": "4ec621d0-41bd-4c36-9080-804bb5c0806e",
  "requestedRole": "DRIVER"
}
```

Use `"requestedRole": "DISPATCHER"` for a dispatcher. The company admin
approves the pending membership. After approval, a fleet manager must create
or update the driver's company profile with the driver's local `userId` to
enable driver actions such as pickup confirmation.

Protected API requests require an issuer-signed bearer token. Tenant scope uses
the signed `company_id` claim when present; otherwise, send the selected company
as an `X-Company-Id` header. The header only selects which tenant to check: the
backend still verifies the token subject maps to an active local user, the
company is active, and that user has an active membership in that company.
This supports standard Supabase tokens and users belonging to multiple
companies without trusting a client-supplied tenant ID for authorization. The
migration also enables PostgreSQL row-level security for company-owned tables;
each transactional service sets the transaction-local
`app.current_company_id` after validating scope. Company creation and join
requests are authenticated onboarding operations that do not require a tenant
header because the user does not yet belong to a company.

`UserAccount.auth_subject` stores the trusted identity provider's JWT `sub`.
Load status transitions are recorded append-only in `load_events`; monetary
values use `BigDecimal`/`NUMERIC` and carry explicit currency codes.

## Company onboarding

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/api/v1/companies` | Create a company; creator becomes company admin |
| `POST` | `/api/v1/company-memberships/join` | Request to join as driver or dispatcher |
| `GET` | `/api/v1/company-memberships/pending` | List pending join requests for company admins |
| `PATCH` | `/api/v1/company-memberships/{membershipId}/activate` | Approve a pending join request |

Creation and join requests require a valid bearer token but do not require an
`X-Company-Id` header. Company creation returns the new company ID; share this
ID with prospective employees. Join requests remain pending until an active
company admin approves them.
Admins can review requests using the pending-memberships endpoint (which
includes the applicant's name, email, requested role, and `membershipId`) and
approve the returned `membershipId` using the activation endpoint.

## Fleet assets

Authenticated company members can view their company's trucks and drivers.
Only active `COMPANY_ADMIN` and `FLEET_MANAGER` members can create or update
them. The company ID is always taken from the verified JWT tenant scope, never
from the request body. Use `INACTIVE` status rather than deleting records.

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/v1/trucks` | List company trucks |
| `GET` | `/api/v1/trucks/{truckId}` | Get a truck |
| `POST` | `/api/v1/trucks` | Create a truck |
| `PUT` | `/api/v1/trucks/{truckId}` | Replace truck details/status |
| `GET` | `/api/v1/drivers` | List company drivers |
| `GET` | `/api/v1/drivers/{driverId}` | Get a driver |
| `POST` | `/api/v1/drivers` | Create a driver |
| `PUT` | `/api/v1/drivers/{driverId}` | Replace driver details/status |
| `GET` | `/api/v1/companies/fleet?companyName={companyName}` | Get company profile, drivers, trucks, and trailers |

All endpoints require a bearer token and either a `company_id` claim or an
`X-Company-Id` header for the company the user is acting in. Membership is
verified against the database.
The company fleet endpoint only resolves a name within that verified company
scope; names belonging to other companies cannot be used to read their fleet.
Create/update requests accept JSON. For example:

```json
{
  "truckNumber": "T-100",
  "vin": "1M8GDM9AXKP042788",
  "make": "Freightliner",
  "model": "Cascadia",
  "modelYear": 2024,
  "truckType": "TRACTOR",
  "capacityLbs": 80000,
  "status": "AVAILABLE"
}
```

Driver records accept `driverCode`, `firstName`, and `lastName`, plus optional
contact, license, emergency-contact, employment-type, status, and `userId`
fields. Link `userId` to an active company member with the `DRIVER` role so that
the driver can confirm pickup for assigned loads.

## Loads

| Method | Endpoint | Purpose |
|---|---|---|
| `GET` | `/api/v1/loads` | List loads in the selected company |
| `GET` | `/api/v1/loads/{loadId}` | Get a company load |
| `POST` | `/api/v1/loads` | Create a draft load |
| `PATCH` | `/api/v1/loads/{loadId}/status` | Advance/cancel a load and record an event |
| `PATCH` | `/api/v1/loads/{loadId}/pickup` | Let the assigned driver confirm pickup |
| `POST` | `/api/v1/loads/{loadId}/assignment` | Assign an accepted load to a driver and truck |

Load creation and status changes are limited to active company
`COMPANY_ADMIN`, `FLEET_MANAGER`, or `DISPATCHER` members. Status changes must
follow the configured lifecycle; invalid transitions return `409 Conflict`.
The assigned driver can confirm pickup only when the load is `AT_PICKUP`; the
endpoint verifies that the authenticated user is linked to the active driver
assignment before changing the load to `PICKED_UP`.
All load queries are scoped to the verified company.
Assignments require an active driver with no active load assignment and an
available truck in the same company. Assignment changes the load to `ASSIGNED`
and marks the truck `ASSIGNED`. Completing or cancelling the load closes the
assignment and returns the truck to `AVAILABLE`.
When the load reaches `AT_PICKUP`, its linked active driver can report pickup:

```http
PATCH /api/v1/loads/{loadId}/pickup
Content-Type: application/json
```

```json
{
  "note": "Pickup completed and freight secured"
}
```

Create a draft load with `POST /api/v1/loads`:

```json
{
  "loadNumber": "LOAD-100",
  "brokerName": "Example Broker",
  "brokerReference": "REF-100",
  "rateAmount": 2500.00,
  "currencyCode": "USD",
  "equipmentType": "VAN",
  "commodity": "Produce",
  "weightLbs": 32000.00,
  "pickupDeadline": "2026-12-01T14:00:00Z",
  "deliveryDeadline": "2026-12-03T18:00:00Z"
}
```

Advance its status with `PATCH /api/v1/loads/{loadId}/status`:

```json
{
  "status": "OFFERED",
  "note": "Load posted for dispatch"
}
```

After advancing an accepted load to `ACCEPTED`, assign its driver and truck:

```http
POST /api/v1/loads/{loadId}/assignment
Content-Type: application/json
```

```json
{
  "driverId": "a5c3c347-f1a6-4a2d-b744-dac47e9f8488",
  "truckId": "39bf0ef7-9273-4f75-b84a-83e57a52f655",
  "notes": "Assigned for morning pickup"
}
```

## Database migration

`V1__replace_core_schema_with_company_model.sql` is a destructive replacement
of the initial organization schema. It drops the old organizations, users,
memberships, loads, and load history and creates the company, fleet, load,
document, expense, safety, communications, and audit schema. Back up the
database before applying it.

For a fresh, empty PostgreSQL schema, run normally. If the disposable database
already contains tables but has no Flyway history table, baseline it at version
0 so Flyway applies V1:

```bash
export FLYWAY_BASELINE_ON_MIGRATE=true
export FLYWAY_BASELINE_VERSION=0
./mvnw spring-boot:run
```

Only enable this for the intended disposable schema: V1 drops existing core
tables. Leave `FLYWAY_BASELINE_ON_MIGRATE` unset or `false` for managed
databases that already have migration history. The migration is PostgreSQL
specific; the local H2 profile disables Flyway.

## Configuration

Set `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`,
`DB_SSL_MODE`, `JWT_ISSUER_URI`, `JWT_JWK_SET_URI`, `JWT_AUDIENCE`,
`SUPABASE_URL`, and `SUPABASE_ANON_KEY` in the runtime environment. Never
commit database credentials or a Supabase service-role key. Signup only needs
the project's publishable/anon key; the JWT settings must match that same
Supabase project.

```bash
export DB_HOST='your Supabase database or pooler host'
export DB_PORT='5432'
export DB_NAME='postgres'
export DB_USERNAME='your Supabase database username'
export DB_PASSWORD='your Supabase database password'
export DB_SSL_MODE='require'
export JWT_ISSUER_URI='your JWT issuer URI'
export JWT_JWK_SET_URI='your JWT JWK set URI'
export JWT_AUDIENCE='your JWT audience'
export SUPABASE_URL='https://your-project-ref.supabase.co'
export SUPABASE_ANON_KEY='your Supabase publishable or anon key'
./mvnw spring-boot:run
```

The `h2` profile provides a local file-backed database for development and
testing:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=h2
```

## Test

```bash
./mvnw test
```
