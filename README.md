# DBFinalProject — AI-Powered Product Safety Monitoring

CSCI 4370 Database Management Final Project

## Important Deadlines

- Development deadline: Saturday, December 5, 2026 @ 11:59 PM EST
- Final integration and testing: Sunday, December 6, 2026,
  before the demo recording
- Demo video recording: Sunday, December 6, 2026,
  tentatively between 6:00 PM and 9:00 PM EST
  (exact start time TBD)
- Official submission deadline: Wednesday, December 9,
  2026, at 6:30 PM EST

All team members should complete, test, and push their assigned
features to GitHub before December 6. The application must be fully
integrated, populated with data, and working before
the demo recording.

The official submission deadline is a hard deadline.
No late submissions or extensions will be accepted.

## Project Overview

Product Safety Monitor is an AI-powered product recall checker that allows users to manage owned products, scan receipts, browse official CPSC recalls, identify potential recall matches, manage alerts, and view inventory statistics.

Recall matches represent potential identifications rather than guaranteed matches. The absence of a matching recall does not guarantee product safety.

## Technology Stack

| Component | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot |
| Build System | Maven |
| Database | MySQL, Docker Compose |
| Database Access | Explicit JDBC |
| Frontend | React, TypeScript, Vite |
| Routing | React Router |
| Styling | CSS |
| Password Security | BCrypt, Spring Security Crypto |
| AI Integration | Gemini API via Java HttpClient |
| Version Control | Git, GitHub |

The project uses explicit JDBC without ORM frameworks or dedicated DTO classes.

## Project Structure

```text
DBFinalProject/
├── backend/
├── frontend/
├── database/
│   ├── schema/
│   │   └── ddl.sql
│   ├── seeds/
│   │   └── data.sql
│   ├── queries/
│   │   ├── inventory_analytics.sql
│   │   └── receipts.sql
│   └── data/
│       └── cpsc_recalls.json
├── docs/
│   ├── ER_Model_Product_Recall.png
│   ├── db_design.pdf
│   ├── prelim.pdf
│   └── schema.md
├── docker-compose.yml
├── datasource.txt
├── .env.example
├── .gitignore
└── README.md
```

## Local Environment

Prerequisites: Git, Docker, JDK 21, Node.js, and npm.

| Service | Configuration |
| --- | --- |
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| Health Endpoint | http://localhost:8080/api/health |
| MySQL Host | localhost |
| MySQL Port | 3307 |
| MySQL Container | dbfinalproject-mysql |
| Database | dbfinalproject |
| Database Username | dbuser |
| Database Password | dbpassword |

Environment variables are configured in the root `.env` file using `.env.example`.

```properties
MYSQL_ROOT_PASSWORD=rootpassword
MYSQL_DATABASE=dbfinalproject
DB_USERNAME=dbuser
DB_PASSWORD=dbpassword
GEMINI_API_KEY=
```

The backend imports `.env` when launched from `backend/`. Vite proxies relative `/api` requests to the backend.

The `.env` file is excluded from version control.

### Gemini API Configuration

Receipt scanning requires a Gemini API key.

1. Obtain an API key from Google AI Studio: https://aistudio.google.com/apikey
2. Set `GEMINI_API_KEY` in the root `.env` file.
3. Restart the backend after updating the key.

Never commit or expose the API key. Receipt images are sent to Gemini for processing, so avoid uploading sensitive personal or payment information.

## Database

Database definitions:

- `docs/schema.md`
- `database/schema/ddl.sql`

| Table | Purpose |
| --- | --- |
| Users | User accounts |
| User_Products | Owned products |
| Receipts | Receipt upload records |
| Recalls | Official recall records |
| Recall_Products | Recalled products |
| Manufacturers | Manufacturer information |
| Recall_Manufacturers | Recall-manufacturer associations |
| Recall_Hazards | Recall hazards |
| Recall_Remedies | Recall remedies |
| Recall_UPCs | Recall UPC identifiers |
| Recall_Matches | User product recall matches |

Database operations follow the exact table names, column names, keys, and constraints defined in the schema.

### Recall Dataset

The official CPSC dataset contains 10,098 unique recall records and is stored in `database/data/cpsc_recalls.json`.

Source:

https://www.saferproducts.gov/RestWebServices/Recall?format=json

API documentation:

https://www.cpsc.gov/Recalls/CPSC-Recalls-Application-Program-Interface-API-Information

Product names are widely available, while manufacturer information, model numbers, and UPCs may be missing.

## Team Responsibilities

Each member implements their assigned frontend interfaces, backend functionality, SQL operations, tests, and query documentation.

| Member | Responsibilities | Feature Branch |
| --- | --- | --- |
| 1 | Authentication, registration, profile, password changes, account deletion, security | `feature/authentication` |
| 2 | Inventory CRUD, product search/filtering, SQL analytics | `feature/inventory-analytics` |
| 3 | CPSC data processing, recall search/details, seed data, first performance index | `feature/recall-data` |
| 4 | Gemini receipt scanning, extraction review, confirmation, receipt history | `feature/receipt-scanner` |
| 5 | Recall matching, alerts, dismissal/history, second performance index | `feature/recall-matching` |

Shared responsibilities include Dashboard integration, database design documentation, application integration, and the final demonstration.

## Frontend Routes

| Route | Interface | Owner |
| --- | --- | --- |
| `/` | Dashboard | Shared |
| `/login` | Login | Member 1 |
| `/register` | Registration | Member 1 |
| `/profile` | Account Profile | Member 1 |
| `/inventory` | Product Inventory | Member 2 |
| `/analytics` | Inventory Analytics | Member 2 |
| `/recalls` | Recall Search | Member 3 |
| `/recalls/:id` | Recall Details | Member 3 |
| `/receipts/scan` | Receipt Scanner | Member 4 |
| `/receipts` | Receipt History | Member 4 |
| `/alerts` | Recall Alerts | Member 5 |

## Development Conventions

### Backend

```text
backend/src/main/java/com/dbfinalproject/
├── BackendApplication.java
├── config/
├── controller/
├── service/
├── repository/
├── model/
├── security/
├── exception/
└── util/
```

Packages and classes are created as needed.

- Controllers handle HTTP requests and responses.
- Services handle business logic and transactions.
- Repositories handle SQL operations.
- JDBC operations use DataSource, Connection, PreparedStatement, ResultSet, and try-with-resources.
- SQL values are parameterized, with allowlisted dynamic identifiers.
- Related database operations use transactions.
- SQL uses snake_case; Java and JSON use camelCase.
- Request and response data use Java maps and collections rather than dedicated DTO classes.
- Backend validation covers input types, required fields, and database length constraints.
- Response fields are explicitly selected to prevent sensitive information exposure.

Tests belong under `backend/src/test/java/com/dbfinalproject/`.

### Frontend

```text
frontend/src/
├── components/
│   ├── Layout.tsx
│   ├── Navbar.tsx
│   └── Sidebar.tsx
├── pages/
├── styles/
│   └── layout.css
├── App.tsx
├── main.tsx
└── index.css
```

- `main.tsx` provides BrowserRouter.
- `App.tsx` defines application routes.
- Layout uses Outlet and Sidebar uses NavLink.
- Login and registration are outside the main application layout.
- Services, types, hooks, and context are added as needed.
- Pages share the existing layout, navigation, CSS variables, and consistent styling.
- Interfaces include appropriate loading, empty, and error states.

## API Conventions

- Application endpoints use the `/api` prefix and plural resource names.
- Frontend requests use relative URLs, such as `fetch('/api/products')`.
- Requests and responses use JSON except for multipart receipt uploads.
- JSON properties use camelCase.
- IDs and counts are numbers; UPCs are strings.
- Dates use `YYYY-MM-DD`; timestamps use `YYYY-MM-DDTHH:mm:ss`.
- Nullable response fields use null; empty collections use empty arrays.
- List endpoints return arrays; individual records return objects.
- Optional request fields may be omitted or null.
- Java maps containing nullable values must support null values; `Map.of()` does not.
- The authenticated user ID is obtained from the server session.

### Member 1 — Authentication and Account Management

| Method | Endpoint | Input | Response |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | email, username, password | User, 201 |
| POST | `/api/auth/login` | email, password | User, 200 |
| POST | `/api/auth/logout` | None | 204 |
| GET | `/api/auth/me` | None | User, 200 |
| GET | `/api/auth/csrf` | None | Token, 200 |
| PUT | `/api/account` | email, username | User, 200 |
| PUT | `/api/account/password` | currentPassword, newPassword | 204 |
| DELETE | `/api/account` | password | 204 |

**User:** userId, email, username, createdAt.

**Token:** `{ "token": "..." }`

- Email is unique and used for login.
- Username does not need to be unique.
- Registration does not automatically log the user in.
- Password changes and account deletion require password verification.
- Invalid credentials return a generic error message.
- Passwords and password hashes are excluded from responses.

### Member 2 — Inventory and Analytics

| Method | Endpoint | Input | Response |
| --- | --- | --- | --- |
| GET | `/api/products` | Optional q, brand | Product array, 200 |
| GET | `/api/products/{id}` | None | Product, 200 |
| POST | `/api/products` | Product input | Product, 201 |
| PUT | `/api/products/{id}` | Product input | Product, 200 |
| DELETE | `/api/products/{id}` | None | 204 |
| GET | `/api/analytics` | None | Analytics, 200 |

**Product input:** productName, brand, modelNumber, upc.

Only productName is required. Other fields are optional nullable strings.

Product response:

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

Analytics response:

```json
{
  "totalProducts": 10,
  "matchedProducts": 2,
  "totalMatches": 3,
  "newAlerts": 1,
  "productsByBrand": [
    {
      "brand": "Example Brand",
      "count": 4
    }
  ]
}
```

- matchedProducts counts distinct owned products with saved matches.
- totalMatches includes dismissed matches.
- newAlerts counts matches with NEW status.
- Analytics uses SQL joins and aggregation.
- Missing brands are displayed as Unknown.
- Empty inventories return zero counts and empty arrays.
- Search q covers product names, brands, model numbers, and UPCs.
- PUT replaces all editable product fields without changing receipt_id.

### Member 3 — Recall Data and Search

| Method | Endpoint | Input | Response |
| --- | --- | --- | --- |
| GET | `/api/recalls` | Optional q, manufacturer, productType, startDate, endDate | Recall summary array, 200 |
| GET | `/api/recalls/{id}` | None | Recall detail, 200 |

**Recall summary:** recallId, recallNumber, recallDate, title.

**Recall detail:** All summary fields plus description, officialUrl, consumerContact, and the following arrays:

| Field | Item Fields |
| --- | --- |
| products | recallProductId, productName, description, productType, categoryId, numberOfUnits |
| manufacturers | manufacturerId, manufacturerName |
| hazards | hazardId, hazardDescription |
| remedies | remedyId, remedyDescription |
| upcs | UPC strings |

- Recall IDs and titles are required.
- Recall numbers, dates, descriptions, URLs, contact information, and recall product attributes other than IDs may be null.
- numberOfUnits is text.
- Search q covers recall titles, descriptions, product names, and manufacturer names.
- Date filters are inclusive.
- Recall searches use SQL filtering and return distinct recall records.
- Recall data is read-only through the application.
- Processed recall data is stored as SQL INSERT statements in `database/seeds/data.sql`.

### Member 4 — AI Receipt Scanner

| Method | Endpoint | Input | Response |
| --- | --- | --- | --- |
| POST | `/api/receipts/scan` | Multipart file | Receipt + extractedProducts, 201 |
| POST | `/api/receipts/{id}/confirm` | products array | Receipt + products, 200 |
| GET | `/api/receipts` | Optional status | Receipt array, 200 |
| GET | `/api/receipts/{id}` | None | Receipt + products, 200 |

**Receipt:** receiptId, fileName, status, uploadedAt.

| Status | Meaning |
| --- | --- |
| PENDING | Processing |
| PROCESSED | Extraction completed; awaiting confirmation |
| FAILED | Processing failed |
| APPROVED | Confirmed products saved |

The multipart field name for receipt uploads is `file`.

Extracted products use Member 2's product input fields. Saved products use Member 2's Product response structure.

Confirmation request:

```json
{
  "products": [
    {
      "productName": "Coffee Maker",
      "brand": "Example Brand",
      "modelNumber": null,
      "upc": null
    }
  ]
}
```

- Receipt uploads support JPEG and PNG images up to 5 MB.
- File size, content type, and image signatures are validated on the backend.
- Gemini requests use Java HttpClient without a separate SDK.
- The Gemini API key remains on the backend.
- Receipt images are not permanently stored by the application.
- Users can review, edit, add, and remove extracted products before saving.
- AI extraction may be inaccurate; users must verify extracted information.
- Unconfirmed extraction results remain in frontend memory; lost results require rescanning.
- Confirmation requires a PROCESSED receipt and at least one valid product.
- Each receipt can only be confirmed once.
- Product insertion with receipt_id and receipt approval occur in one JDBC transaction.
- Receipt history supports status filtering and associated product retrieval.
- All receipt operations require authentication and enforce user ownership.
- SQL statements are documented in `database/queries/receipts.sql`.

#### Receipt Scanner Tests

The receipt scanner includes repository, service, and controller tests covering database operations, transaction rollback, input validation, authentication, and API responses.

Run from `backend/`:

    ./mvnw test -Dtest=ReceiptRepositoryTest,ReceiptServiceTest,ReceiptControllerTest

Repository tests require the configured MySQL database. Service and controller tests use mocks and do not call Gemini.

### Member 5 — Recall Matching and Alerts

| Method | Endpoint | Input | Response |
| --- | --- | --- | --- |
| POST | `/api/matches/check` | None | Check summary, 200 |
| GET | `/api/matches` | Optional status, userProductId | Match array, 200 |
| GET | `/api/matches/{id}` | None | Match, 200 |
| PATCH | `/api/matches/{id}/status` | status | Match, 200 |
| GET | `/api/matches/multiple-notices` | None | Multiple-notice product array, 200 |

**Match:** matchId, userProductId, productName, brand, modelNumber, upc, recallId, recallTitle, recallDate, officialUrl, hazards, remedies, matchReason, status, matchedAt.

recallDate and officialUrl may be null. hazards and remedies are string arrays ([] when none).

**Multiple-notice product:** userProductId, productName, brand, noticeCount, newCount, latestRecallDate.

**Check summary:** checkedProducts, newMatches, totalMatches.

| Status | Meaning |
| --- | --- |
| NEW | Newly identified potential recall |
| VIEWED | Reviewed by user |
| DISMISSED | Dismissed by user |

- Matching uses normalized product names, keywords, available manufacturer information, exact UPCs, and description fallback.
- Rules, strongest first: (1) exact UPC; (2) model number found in the recall title or description; (3) product-name keywords found in the recall.
- Brand is optional. When a brand is entered, it must appear as whole words in the recall title, recalled product names, manufacturer names or description, and product-name keywords may be found anywhere in the recall, including its description.
- Without a brand, a model number needs at least 5 characters, and a product name needs at least two keywords that all appear in the recall title or in one recalled product name. One-word names and brand-only products never match.
- A UPC or model number that conflicts with the identifiers a recall lists excludes that recall from rule 3.
- Disallowed status changes return 409.
- Each match includes a match reason and a link to recall details.
- Each owned product and recall pair has at most one match.
- NEW matches can become VIEWED or DISMISSED.
- VIEWED matches can become DISMISSED.
- Repeating the current status is permitted.
- Repeated checks preserve valid matches, statuses, and timestamps.
- Stale matches are removed.
- Dismissed matches remain in history while the underlying match remains valid.

### HTTP Status Codes

| Code | Meaning |
| --- | --- |
| 200 | Successful request |
| 201 | Record created |
| 204 | Success without response body |
| 400 | Invalid input |
| 401 | Unauthenticated or invalid credentials |
| 403 | Forbidden or invalid CSRF token |
| 404 | Missing or unowned resource |
| 409 | Conflict |
| 413 | File too large |
| 415 | Unsupported file type |
| 500 | Unexpected server error |
| 502 | External AI service failure |

Error response:

```json
{
  "message": "Product not found"
}
```

Error responses exclude credentials, password hashes, SQL errors, and stack traces.

## Authentication and Security

Member 1 implements shared authentication and protected route handling.

### Passwords and Sessions

- BCrypt hashes are stored in `Users.password`.
- Passwords exceeding BCrypt's 72-byte input limit are rejected.
- HTTP sessions contain an Integer `userId` attribute.
- Session IDs are renewed after login.
- Sessions are invalidated on logout and account deletion.
- JSESSIONID cookies use HttpOnly and SameSite=Lax.
- Secure cookies are used for HTTPS deployments and non-Secure cookies for local HTTP development.
- Session inactivity timeout is 30 minutes.
- Passwords and session IDs are not stored in browser storage.

Public endpoints:

```text
GET  /api/health
GET  /api/auth/csrf
POST /api/auth/register
POST /api/auth/login
```

All other application endpoints require authentication.

### CSRF Protection

- A secure random CSRF token is stored in the HTTP session.
- The frontend retrieves the token through `GET /api/auth/csrf`.
- POST, PUT, PATCH, and DELETE requests include the `X-CSRF-Token` header, including login, registration, and receipt uploads.
- Tokens are validated on the backend.
- A new token is generated after login and retrieved by the frontend.
- The frontend stores the token in memory.

### Authorization

- The authenticated user ID comes from the server session.
- Personal record operations require ownership verification.
- Associated receipts and products must belong to the same user.
- Missing or unowned personal resources return 404.
- The frontend checks `/api/auth/me` on application load or refresh.
- Unauthenticated users are redirected to login.
- Successful logins redirect to Dashboard.
- Authentication state is cleared after logout or session expiration.
- Backend authorization is required independently of frontend route guards.

Member 1 documents implemented password security in `security.txt`.

## Cross-Feature Integration

### Inventory and Receipts

- Members 2 and 4 share product fields and validation.
- Both features save products to `User_Products`.
- Receipt-confirmed products store the associated receipt_id in `User_Products`.
- Manually added products have a NULL receipt_id.
- Product insertion functionality is shared where appropriate.
- Related operations use shared JDBC transactions rather than internal HTTP calls.
- Products are not automatically merged based on matching names or identifiers.
- Receipt-confirmed products appear in Inventory and can be edited or deleted.
- Deleting a receipt sets associated receipt_id values to NULL without deleting inventory products.

### Recall Data and Matching

- Member 5 queries Member 3's shared recall tables.
- The Alerts page includes a manual Check for Recalls button calling `POST /api/matches/check`.
- Recall checks include all owned products, including receipt-confirmed products.
- Adding products does not automatically trigger matching.
- Editing productName, brand, modelNumber, or upc clears the affected product's existing matches within the update transaction.
- Users can manually recheck after adding or editing products.
- Product deletion removes related matches through foreign key cascades.

### Analytics and Dashboard

- Analytics reads current saved products and matches from the database.
- Analytics refreshes when the page loads.
- Dashboard reuses existing endpoints.
- Account deletion uses existing cascades and leaves shared CPSC recall data intact.

### Project Scope

The application focuses on CPSC recall data, manual recall checks, in-app alerts, and AI-assisted receipt scanning.

Scheduled recall checks, automatic recall synchronization, email notifications, custom machine learning, and additional recall datasets are outside the project scope.

## SQL Requirements

- At least six independent meaningful SQL statements connected to user interfaces.
- Retrieval, insertion, update, and deletion operations.
- At least three nontrivial joins and/or aggregation queries.
- Prepared statements for application SQL.
- At least two indexes optimizing at least two queries.

| Member | SQL Responsibilities |
| --- | --- |
| 1 | Registration, authentication, profile retrieval/update, password change, account deletion |
| 2 | Inventory CRUD/filtering, stale match deletion, joined statistics, COUNT DISTINCT, GROUP BY brand |
| 3 | Recall search across related tables, recall details, associated records |
| 4 | Receipt insertion/status updates, product insertion with receipt_id, receipt history joins |
| 5 | Recall matching, match insertion, joined alerts, status updates, stale match deletion |

### Query Documentation

All members contribute their implemented retrieval and modification statements to `queries.sql`.

Each statement includes a comment explaining its purpose and associated UI URL.

```sql
-- Purpose: Retrieve products owned by the authenticated user.
-- UI path: /inventory
SELECT user_product_id, product_name, brand,
       model_number, upc, added_at
FROM User_Products
WHERE user_id = ?;
```

### Seed Data

Member 3 prepares realistic CPSC recall data using `database/data/cpsc_recalls.json`.

- SQL INSERT statements are stored in `database/seeds/data.sql`.
- At least one table must contain more than 1,000 meaningful records.
- Data sources and generation methods are documented in `datasource.txt`.
- Demonstration data includes realistic users and inventory.
- Members 1 and 3 coordinate at least three working demonstration accounts with securely hashed passwords; include their login credentials in the final `readme.txt`.

### Performance Indexes

| Member | Target Query | Candidate Index |
| --- | --- | --- |
| 3 | Recall date filtering | `Recalls(recall_date)` |
| 5 | Exact UPC matching | `Recall_UPCs(upc)` |

Candidate indexes may change based on performance measurements.

Performance testing uses a populated database, identical query parameters, repeated execution time measurements before and after indexing, and EXPLAIN or EXPLAIN ANALYZE.

Finalized indexes are added to `ddl.sql` after baseline measurements.

Members 3 and 5 document index creation statements, affected queries, and measured execution times before and after indexing in `perf.txt`.

## Git Workflow

- Develop assigned features on their respective feature branches.
- Keep branches updated with main.
- Use focused commits and test functionality before merging.
- Coordinate changes to shared files, schema, routes, API contracts, and services.
- Exclude `.env`, real credentials, API keys, dependency directories, and build output from commits.

## Current Project Status

The shared backend, frontend, navigation, and 11-table database schema have been implemented and verified locally.

Member 4 has completed Gemini receipt scanning, extraction review, transactional product confirmation, receipt history, SQL documentation, and automated tests. Receipt scanning and inventory integration have been verified locally.

Final feature branch integration, populated database verification, cross-feature testing, and submission preparation remain team responsibilities.

## Assignment and Submission

The official assignment instructions take precedence over this development guide. Check the exact deadline and time on eLC; no late submissions or extensions are permitted.

### Implementation Requirements

- [x] Preliminary report completed: title, problem/domain, proposed solution and interfaces, preliminary ER diagram, and technologies.
- [x] Real-world application topic and database design documented.
- [x] ER model with at least five meaningful entity sets, relationships, ER-to-table conversion and constraints.
- [x] Wide relation, functional dependencies, 3NF or BCNF normalization steps, final relations, and justification of the chosen schema documented in `db_design.pdf` (team to verify final correctness).
- [x] Java/Spring Boot Maven foundation, Docker MySQL schema and JDBC connectivity tested locally.
- [ ] At least four distinct meaningful interfaces whose primary content comes from MySQL; login and registration do not count.
- [ ] At least six independent meaningful SQL statements covering retrieval, insertion, update and deletion, connected to UI features.
- [ ] At least three non-trivial join and/or aggregation queries.
- [ ] Prepared statements for application SQL.
- [ ] At least two indexes optimizing at least two queries, with before/after timings on populated data.
- [ ] Signup, login and secure password storage.
- [ ] Realistic demonstration data, with more than 1,000 rows in at least one table.
- [ ] Working, integrated web application; verify that it compiles and runs.

AI integration is strongly encouraged, not mandatory; Gemini receipt scanning is the team's planned integration. The professor permits AI for application development, research and documentation.

### Submission Checklist

| Required deliverable | Responsibility | Current status / action |
| --- | --- | --- |
| `prelim.pdf` | Team | Completed; save in `docs/` and include in final submission |
| `db_design.pdf` | Team | Present in `docs/`; verify final version |
| `ddl.sql` | Team; Members 3 and 5 add measured indexes | Present; update if needed |
| `data.sql` | Member 3, coordinate with Member 1 | Populate realistic data and three demo accounts |
| `datasource.txt` | Member 3 / team | Present; document actual source and generation methods |
| `queries.sql` | All members | Include every implemented retrieval/modification query, purpose comment and UI URL path |
| `perf.txt` | Members 3 and 5 | Index creation statements, affected queries, execution times before and after indexing on populated data |
| `security.txt` | Member 1 | Describe implemented secure password storage |
| Demo video | All members | Compile/start, populated database, every UI and fulfilled requirement; every member narrates and introduces themselves |
| Working web app code | All members | Integrate and test all features |
| `readme.txt` | Team | Prepare separately from this README |
| Signed group member contribution form | All members | Obtain form on eLC and collect every signature |

### Final readme.txt

Include group name, all team member names, individual contributions under each name, all technologies and third-party libraries, applicable instructor permission email titles, database name, JDBC database username and password, and three working test username/password pairs from demo data. Because this application logs in by email, provide the corresponding login email for each account. Include compilation and startup commands and URLs. Use only local/demo credentials, never personal passwords or API keys.

### Demo and Final Verification

- [ ] Merge and test all feature branches; integrate dashboard with real database data.
- [ ] Test cross-feature behavior, ownership checks, authentication and security.
- [ ] Verify row counts, demo accounts, all SQL documentation and performance measurements.
- [ ] Test compilation, database setup and application startup from a fresh clone or clean submission copy.
- [ ] Record a narrated demo with populated data, compilation/startup, every developed interface and all fulfilled requirements. Each member must participate and state their name before speaking. The video is worth up to 20% of the grade and will be published on eLC; avoid exposing private credentials.
- [ ] Confirm all 12 deliverables and required library approvals; collect signed contribution form.
- [ ] Check exact eLC deadline, package all deliverables in a ZIP, submit, redownload and verify that all files are present, uncorrupted and executable.

Projects that do not compile, cannot be executed, or fail to adhere to the required structure and instructions will receive a grade of zero. The signed contribution form is required to earn points. 

## External Libraries

Permitted without explicit prior permission: built-in Java libraries, client-side JavaScript libraries, Spring Boot, and libraries included in the original Project 2 starter code.

For other external libraries, check licensing restrictions and obtain written instructor permission before use. Include the group ID in the permission email title and list the library and email title in the final `readme.txt`. Verify whether Spring Security Crypto and MySQL Connector/J are covered by the exemptions or Project 2 starter dependencies; do not assume permission has been granted. The Gemini integration uses Java HttpClient rather than a separate Gemini SDK.
