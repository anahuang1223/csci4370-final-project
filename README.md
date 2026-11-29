# DBFinalProject — AI-Powered Product Safety Monitoring

CSCI 4370 Database Management Final Project

## Project Overview

The application helps users manage their product inventory, scan receipts, browse product recalls, and identify potential recall matches using CPSC recall data. It also provides inventory and recall analytics.

## Technology Stack

- Backend: Java 21, Spring Boot, Maven
- Database: MySQL in Docker, explicit JDBC
- Frontend: React, TypeScript, Vite, React Router, CSS
- Password hashing: BCrypt (Spring Security Crypto)
- Planned AI integration: Gemini API, accessed from the backend

## Local Setup

### Prerequisites

Install Git, Docker with Docker Compose, JDK 21, and a Node.js version compatible with the project's Vite version (with npm). The backend includes a Maven wrapper.

Clone the team repository and open a terminal in its root directory. The commands below use Windows syntax for the Maven wrapper; on macOS/Linux use `./mvnw` instead of `.\mvnw.cmd`.

### 1. Start MySQL

```sh
docker compose up -d
docker compose ps
```

Default local database configuration:

| Setting | Value |
| --- | --- |
| Docker service | `mysql` |
| Host | `localhost` |
| Host port | `3307` |
| Database | `dbfinalproject` |
| Username | `dbuser` |
| Password | `dbpassword` (local development only) |
| JDBC URL | `jdbc:mysql://localhost:3307/dbfinalproject` |

Use the actual configured credentials if you override these defaults.

### 2. Initialize the database

Once the team has finalized and committed `database/schema/ddl.sql`, run the following from the repository root on a fresh database:

```sh
docker compose cp database/schema/ddl.sql mysql:/tmp/ddl.sql
docker compose exec mysql mysql -u dbuser -p dbfinalproject
```

Enter the local database password when prompted. At the MySQL prompt:

```sql
source /tmp/ddl.sql;
show tables;
exit;
```

The current schema contains 12 tables. The DDL is not intended to be rerun over existing tables. Do not drop existing data merely to rerun setup.

The recall seed file, `database/seeds/data.sql`, is pending completion. Once available, load it after the schema using the same copy-and-source procedure. Follow the recall data owner's import instructions; do not repeatedly import the seed data without checking whether it is safe to do so.

### 3. Configure the environment

The backend imports an optional root `.env` file as properties when launched from `backend/`. Supported backend settings include:

```properties
MYSQL_DATABASE=dbfinalproject
DB_USERNAME=dbuser
DB_PASSWORD=dbpassword
GEMINI_API_KEY=
```

These are example local settings. If changing database settings, ensure they match Docker's configuration. Keep real secrets out of Git and never expose the Gemini API key in frontend code. Verify that `.env` is ignored before adding secrets.

### 4. Start the backend

From the repository root:

```cmd
cd backend
.\mvnw.cmd spring-boot:run
```

The backend runs at `http://localhost:8080`. Keep this terminal running.

### 5. Start the frontend

In a separate terminal, from the repository root:

```sh
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173` (or the URL printed by Vite). The Dashboard page should display the shared navigation layout and a System Status panel containing:

```text
Frontend: Connected
Backend: Connected
Database: Connected
```

Vite forwards relative `/api` requests to `http://localhost:8080` during development. Production hosting and API forwarding have not yet been established.

## Testing

The following checks have passed on one local development environment:

- Database schema creation and representative constraints
- Spring Boot startup
- JDBC database connectivity
- Frontend, backend, and database connectivity
- Client-side routing and navigation
- Responsive layout testing
- Frontend production build
- Frontend ESLint checks

Each team member should verify their own setup.

### Database connection test

With MySQL running and the schema initialized, run from `backend/` once `DatabaseConnectionTest.java` is available in the shared repository:

```cmd
.\mvnw.cmd "-Dtest=DatabaseConnectionTest" test
```

The test executes `select count(*) from Users` using JDBC. Expect `Database connection successful!` and `BUILD SUCCESS`. The number of users depends on the data loaded.

### Frontend build

From `frontend/`:

```sh
npm run build
```

This checks TypeScript compilation and generates the production bundle. A successful build does not by itself verify production deployment.

### Frontend linting

From `frontend/`:

```sh
npm run lint
```

This checks frontend code for ESLint violations.

### Frontend navigation testing

With the frontend running, verify that:

- Each sidebar link displays the corresponding page.
- The active navigation link is highlighted.
- Browser back and forward navigation works.
- Direct URLs and page refreshes work.
- Dynamic recall detail routes work.
- Login and registration pages appear without the shared application layout.
- Invalid URLs display a Page Not Found message.
- The layout remains usable at desktop and mobile screen widths.

## Proposed Shared Development Conventions

The following conventions are proposed for team review. They are not all implemented or finalized.

### Backend Structure

```text
backend/src/main/java/com/dbfinalproject/
├── BackendApplication.java
├── config/       # Spring configuration
├── controller/   # REST endpoints (HealthController already exists)
├── service/      # Business logic, validation, transactions
├── repository/   # JDBC and SQL operations
├── model/        # Application entities
├── dto/          # API request and response objects
├── security/     # Authentication and authorization
├── exception/    # Error handling
└── util/         # Shared helpers
```

Tests belong under `backend/src/test/java/com/dbfinalproject/`. Create packages as needed rather than adding empty placeholder classes.

### Frontend Structure

```text
frontend/src/
├── assets/
├── components/
│   ├── Layout.tsx
│   ├── Navbar.tsx
│   └── Sidebar.tsx
├── pages/
│   ├── DashboardPage.tsx
│   ├── LoginPage.tsx
│   ├── RegisterPage.tsx
│   ├── ProfilePage.tsx
│   ├── InventoryPage.tsx
│   ├── AnalyticsPage.tsx
│   ├── RecallsPage.tsx
│   ├── RecallDetailsPage.tsx
│   ├── ReceiptScannerPage.tsx
│   ├── ReceiptsPage.tsx
│   └── AlertsPage.tsx
├── styles/
│   └── layout.css
├── App.tsx
├── App.css
├── index.css
└── main.tsx
```

Additional directories should be created as needed:

- `services/` — Backend API calls
- `types/` — TypeScript types and interfaces
- `hooks/` — Reusable React hooks
- `context/` — Shared application state
- `utils/` — Shared helper functions

### Database and Java Conventions

- Follow the finalized `docs/schema.md` and `database/schema/ddl.sql` for table and column names, keys, and constraints. Preserve table-name casing across platforms.
- Use `snake_case` for SQL columns and `camelCase` for Java variables and JSON properties.
- Use explicit JDBC (`DataSource`, `Connection`, `PreparedStatement`, `ResultSet`) and try-with-resources.
- Parameterize user-supplied values. Allowlist dynamic SQL identifiers or sort options rather than concatenating untrusted input.
- Keep SQL operations in repository classes. Services coordinate business rules and transactions; controllers handle HTTP requests and responses.
- Use a shared connection or appropriate transaction management for operations that must succeed or fail together.
- Verify ownership of user-specific records. When associating a receipt with a product, ensure both belong to the same authenticated user.
- Record application SQL statements, their purposes, and associated UI paths in `queries.sql`.
- Do not introduce ORM frameworks or additional dependencies without checking course restrictions and coordinating with the team.

### API Conventions

- Prefix endpoints with `/api` and use plural resource names.
- Use JSON for ordinary requests and responses; use multipart form data for receipt uploads.
- Use relative URLs in frontend requests, such as `fetch('/api/products')`.
- Use camelCase JSON properties, preserve UPCs as strings, and use ISO-style date/time strings.
- Validate input on the server; frontend validation is supplemental.
- Never return password hashes, secrets, SQL errors, or stack traces to clients.

Proposed inventory endpoints (coordinate exact contracts before implementation):

| Method | Endpoint | Purpose |
| --- | --- | --- |
| GET | `/api/products` | List authenticated user's products |
| GET | `/api/products/{id}` | Retrieve a product |
| POST | `/api/products` | Add a product |
| PUT | `/api/products/{id}` | Update a product |
| DELETE | `/api/products/{id}` | Delete a product |
| GET | `/api/analytics` | Inventory and recall statistics |

Example product response:

```json
{
  "userProductId": 1,
  "productName": "Coffee Maker",
  "brand": "Example Brand",
  "modelNumber": "CM100",
  "upc": "012345678901",
  "addedAt": "2026-11-29T16:00:00"
}
```

Use consistent HTTP status codes:

| Status | Purpose |
| --- | --- |
| 200 | Successful retrieval or update |
| 201 | Record created |
| 204 | Successful operation with no response body |
| 400 | Invalid request |
| 401 | Authentication required |
| 403 | Permission denied |
| 404 | Resource not found |
| 409 | Conflicting operation |
| 500 | Unexpected server error |

Proposed error response:

```json
{"message": "Product not found"}
```

### Authentication and Security

Coordinate the exact authentication contract with Member 1 before implementing protected features.

- Use server-side HTTP sessions with the authenticated user ID stored as `userId`.
- Hash passwords with BCrypt; never store plaintext passwords.
- Renew the session ID after login and invalidate the session on logout.
- Use HttpOnly session cookies, an appropriate SameSite policy, and Secure cookies in HTTPS deployments.
- Implement server-validated CSRF protection for state-changing requests and agree on how the frontend obtains and submits the token.
- Derive the current user ID from the session, not from client-provided ownership fields.
- Enforce authorization on the backend for every protected operation. Frontend route guards are not a security boundary.
- Keep the Gemini API key on the backend.

### Frontend Navigation

| Route | Page | Owner |
| --- | --- | --- |
| `/` | Dashboard | Shared |
| `/login` | Login | Member 1 |
| `/register` | Registration | Member 1 |
| `/profile` | Profile | Member 1 |
| `/inventory` | Inventory | Member 2 |
| `/analytics` | Analytics | Member 2 |
| `/recalls` | Recall browsing | Member 3 |
| `/recalls/:id` | Recall details | Member 3 |
| `/receipts/scan` | Receipt scanner | Member 4 |
| `/receipts` | Receipt history | Member 4 |
| `/alerts` | Recall matches | Member 5 |

React Router is used for client-side routing. Client-side JavaScript libraries are permitted under the course requirements.

- `main.tsx` initializes `BrowserRouter`.
- `App.tsx` defines the application routes.
- `Layout.tsx` provides the shared application layout and renders nested pages using `Outlet`.
- `Navbar.tsx` provides the shared application header.
- `Sidebar.tsx` uses `NavLink` for navigation and active-link highlighting.
- Login and registration pages are rendered outside the shared application layout.
- Invalid routes display a Page Not Found message.

All planned routes currently have placeholder pages. Feature-specific functionality will be implemented by the responsible team members.

Authentication and protected routes have not yet been implemented. Coordinate their implementation with Member 1.

Use regular CSS for styling. Global styles and shared CSS variables are defined in `index.css`, while shared layout styles are defined in `styles/layout.css`.

Use consistent forms, buttons, tables, and loading, empty, and error states when implementing individual features. Coordinate major changes to shared components and styles with the team.

## Team Responsibilities

| Member | Feature | Coordination |
| --- | --- | --- |
| 1 | Authentication and user management | Session contract, security documentation |
| 2 | Product inventory and analytics | Product CRUD, search/filter, ownership, SQL aggregation |
| 3 | Recall data | CPSC data import, recall browsing, seed SQL, index testing |
| 4 | Receipt scanning | Gemini integration, receipt processing, inventory insertion |
| 5 | Recall matching | Matching and alerts, match refresh behavior, index testing |

Members 2, 4, and 5 should coordinate product insertion and recall-match refresh behavior. Members 3 and 5 should coordinate index selection and performance measurements. Final endpoint contracts and status values for receipts and matches remain pending.

## Git Workflow (Proposed)

1. Finalize and review the shared foundation before branching into individual features.
2. Pull the latest agreed integration branch and verify local setup.
3. Create a feature branch for your assigned work:

   - `feature/authentication`
   - `feature/inventory-analytics`
   - `feature/recall-data`
   - `feature/receipt-scanner`
   - `feature/recall-matching`

4. Make focused commits and coordinate changes to shared files, schema, routes, and API contracts.
5. Test your changes and submit them for team review before merging into the agreed integration branch.

Do not commit real credentials, `.env`, generated build output, or dependency directories. Check `git status` before committing.

## Remaining Shared Foundation Tasks

- [x] Implement and test the database DDL locally.
- [x] Verify backend startup and JDBC connectivity.
- [x] Verify frontend, backend, and database connectivity.
- [x] Select and install the routing library.
- [x] Implement shared frontend layout and styling.
- [x] Create placeholder pages and configure routes.
- [x] Verify navigation and responsive behavior.
- [x] Pass frontend production build and lint checks.
- [ ] Finalize the ER diagram and compare it with `schema.md` and `ddl.sql`.
- [ ] Finalize `db_design.pdf` and confirm preliminary documentation requirements.
- [ ] Review and agree on the proposed development conventions.
- [ ] Finalize receipt and match status values, API contracts, and shared authentication behavior.
- [ ] Commit the shared frontend foundation.
- [ ] Commit the database connection test.
- [ ] Commit the development guide.
- [ ] Commit the reviewed DDL.
- [ ] Have all five members verify their local setup before individual development.

## Course Submission Documentation

This README is a development guide, not a replacement for the required submission `readme.txt`. Keep the required design documents, SQL scripts, data source documentation, query documentation, performance measurements, security documentation, contribution information, and demo materials aligned with the official assignment instructions.
