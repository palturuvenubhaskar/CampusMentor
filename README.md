# CampusMentor

A college-wide class mentor management platform centered on the **Class Mentor's daily workflow** — attendance register, leave approvals, student profiles, academic marks, mentoring logs, student development records, and scoped Excel/PDF reporting.

## Roles & Access Scopes

| Role | Scope | Primary Responsibilities |
|---|---|---|
| **Admin** | Institution | Configure departments, academic years, semesters, branches, sections, batches, subjects, classes, grading/attendance policies; manage faculty/HOD accounts and mentor assignments; onboard and bulk-import students; review audit logs |
| **HOD** | Assigned department | Monitor department classes, attendance, leave, and mentoring; verify and approve or return submitted exam marks without direct value edits |
| **Class Mentor** | Assigned class (one active class at a time) | Manage daily attendance register, review leave requests and resolve attendance conflicts, create class subject offerings, enter/import marks, record mentoring sessions, and manage student development evidence |
| **Student** | Own permitted records | Read-only view of profile, attendance, published marks/results, shared mentoring action plans, and published development records; submit and track leave requests |

All authorization boundaries and data scopes are enforced server-side.

## Key Features

- **Authentication & Recovery:** Username-based login with server-side HTTP sessions (`HttpOnly`, `SameSite=Lax`), CSRF protection (`XSRF-TOKEN` / `X-XSRF-TOKEN`), login rate limiting, forced temporary-password changes, Admin password resets, and self-service **Forgot password / Reset password** via SMTP with single-use SHA-256-hashed expiring tokens.
- **Daily Attendance Register:** One record per student, class, and date (`P` Present, `A` Absent, `L` Approved Leave, `H` Holiday, `-` Not Marked). Official attendance percentage is `Present / (Present + Absent)`, excluding `L`, `H`, and `-` from the denominator while displaying leave totals separately. Configurable threshold (default `75%`).
- **Leave Workflow & Conflict Resolution:** `PENDING -> APPROVED | REJECTED` (plus auditable cancellation). Approving leave over existing attendance preserves the original entries and flags conflicts for explicit per-date mentor resolution with reason and audit trail.
- **Longitudinal Student Records:** Immutable `StudentEnrollment` history per academic period so moving between semesters, classes, or mentors preserves prior attendance, marks, and mentoring records. Excel student import with template download, validation preview, and row-level error reporting.
- **Academics & Grading Engine:** Admin-managed master subject catalogue and configurable grading policy (grade bands, grade points, pass thresholds, credit weighting, rounding); Class Mentor subject offerings, manual/Excel marks entry, SGPA/CGPA/backlog tracking, and HOD verification workflow.
- **Mentoring & Student Development:** Separate internal mentor notes (hidden from students) and shareable student action plans; development records (courses, certifications, achievements, internships, projects) with private document storage.
- **Scoped Reports & Exports:** Role-scoped cohort reports and individual student summaries exported to `.xlsx` (Apache POI) and `.pdf` (PDFBox).

## Tech Stack

- **Backend:** Java 21, Spring Boot 3.5.16 (Maven Wrapper), Spring Security, Spring Data JPA (`ddl-auto: validate`), Flyway (`V1`–`V9`), PostgreSQL 16, Apache POI 5.4.0, Apache PDFBox 3.0.4, Spring Mail
- **Frontend:** React 19, TypeScript (strict), Vite 8, Tailwind CSS 4, TanStack Query 5, React Router 7, Lucide icons, Fontsource (Geist & Plus Jakarta Sans)

## Repository Structure

```text
CampusMentor/
├── backend/                  # Spring Boot modular monolith + Flyway migrations
├── frontend/                 # Vite + React + TypeScript SPA
└── scripts/
    ├── init-db.sql           # Creates dev role (`mentor`) and `mentor` / `mentor_test` DBs
    ├── create-admin.cmd      # Windows launcher for first-admin bootstrap
    ├── create-admin.ps1      # Prompts securely for initial Admin credentials and boots backend
    ├── seed-demo-data.ps1    # Seeds synthetic demo department, class, faculty, and students
    ├── run-checks.ps1        # Runs backend test suite + frontend typecheck, lint, and build
    ├── backup-db.ps1         # Custom-format pg_dump backup with SHA-256 checksum
    └── restore-db.ps1        # Checksum-verified pg_restore helper
```

## Local Setup

### Prerequisites

- **Java 21** (Maven Wrapper included in `backend/`)
- **Node.js 24+** / **npm**
- **PostgreSQL 16** running on `localhost:5432`

### 1. Initialize Databases

Run once as a PostgreSQL superuser:

```powershell
& 'C:\Program Files\PostgreSQL\16\bin\psql.exe' -U postgres -h localhost -f scripts/init-db.sql
```

This creates the local `mentor` role and the `mentor` (dev) and `mentor_test` (test) databases.

### 2. Create First Administrator & Start Backend

A fresh database has no accounts. Use the interactive launcher to create the first Admin account without saving credentials in files or shell history:

```powershell
.\scripts\create-admin.cmd
```

For subsequent runs after the Admin account exists:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

- Backend runs on `http://localhost:8080`.
- Health endpoint: `GET http://localhost:8080/api/health`.

### 3. Start Frontend

```powershell
cd frontend
npm install
npm run dev
```

- Frontend runs on `http://localhost:5173` and proxies `/api` requests to `http://localhost:8080`.

### 4. Seed Synthetic Demo Data (Optional)

With the backend running:

```powershell
.\scripts\seed-demo-data.ps1 -AdminUsername "<your-admin-username>" -AdminPassword "<your-admin-password>"
```

### 5. Run Verification Checks

Runs all backend integration/unit tests (against `mentor_test`), then frontend typecheck, lint, and production build:

```powershell
.\scripts\run-checks.ps1
```

## Configuration (Environment Variables)

Defaults in `backend/src/main/resources/application.yml` can be overridden via environment variables:

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/mentor` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `mentor` | Database username |
| `DB_PASSWORD` | `mentor_dev_password` | Database password (always override in production) |
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `SESSION_COOKIE_SECURE` | `false` | Set `true` behind HTTPS reverse proxy |
| `STORAGE_LOCAL_DIR` | `storage` | Private local upload directory outside web root |
| `BOOTSTRAP_ADMIN_USERNAME` | _(unset)_ | Initial Admin username (used once on empty DB) |
| `BOOTSTRAP_ADMIN_PASSWORD` | _(unset)_ | Initial Admin password (10–100 chars, letters + digits) |
| `MAIL_HOST` | _(unset)_ | SMTP host for forgot-password email delivery (blank disables email resets) |
| `MAIL_PORT` | `587` | SMTP server port |
| `MAIL_USERNAME` | _(unset)_ | SMTP username |
| `MAIL_PASSWORD` | _(unset)_ | SMTP password |
| `MAIL_SMTP_AUTH` | `true` | Enable SMTP authentication |
| `MAIL_SMTP_STARTTLS` | `true` | Enable STARTTLS |
| `MAIL_FROM` | `no-reply@campusmentor.local` | Sender address for password reset emails |
| `APP_PUBLIC_URL` | `http://localhost:5173` | Public frontend origin used inside reset links |
| `PASSWORD_RESET_TTL_MINUTES` | `30` | Password reset token lifetime in minutes |

## Database Backup & Restore

```powershell
# Create compressed backup + .sha256 sidecar in backups/
.\scripts\backup-db.ps1 -Database mentor -Password "<db-password>"

# Verify checksum and restore into target database
.\scripts\restore-db.ps1 -BackupFile "backups\mentor-YYYYMMDD-HHmmss.dump" -Database mentor -Password "<db-password>"
```
