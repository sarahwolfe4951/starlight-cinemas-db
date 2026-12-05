# Starlight Cinemas - Database & Access Control Project (Option B)

This repository contains the PostgreSQL database schema, least privilege role setup, and Java parameterized query demonstration for **Starlight Cinemas**.

## Prerequisites
- **Docker Desktop** (runs PostgreSQL 18 locally)
- **Java 17** or newer
- **Apache Maven** (automatically downloads the PostgreSQL JDBC driver)

## 1. Configure Environment Variables

No passwords are stored in this repository. Copy the sample file to create your local `.env` file (which is excluded using `.gitignore`):

```bash
cp .env.example .env
```

Open `.env` and replace every `REPLACE_WITH_...` placeholder with your own local passwords.

## 2. Start the Local PostgreSQL Database

From the project root folder, start the PostgreSQL 18 container:

```bash
docker compose up -d
```

## 3. Run the Database Setup Script (`setup.sql`)

Run `setup.sql` to create the 4 tables (`users`, `movies`, `loyalty_members`, `sales`), load sample data, and create the 4 least privilege roles (`team_member`, `shift_supervisor`, `general_manager`, `hr_payroll`).

**Windows (PowerShell):**

```powershell
Get-Content setup.sql -Raw | docker exec -i --env-file .env starlight_db sh -c '
  psql -U "$POSTGRES_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 \
    -v team_member_pw="$TEAM_MEMBER_PASSWORD" \
    -v shift_supervisor_pw="$SHIFT_SUPERVISOR_PASSWORD" \
    -v general_manager_pw="$GENERAL_MANAGER_PASSWORD" \
    -v hr_payroll_pw="$HR_PAYROLL_PASSWORD"
'
```

**Mac / Linux (or Git Bash):**

```bash
set -a && source .env && set +a
docker exec -i starlight_db psql -U "$POSTGRES_USER" -d "$DB_NAME" -v ON_ERROR_STOP=1 \
  -v team_member_pw="$TEAM_MEMBER_PASSWORD" \
  -v shift_supervisor_pw="$SHIFT_SUPERVISOR_PASSWORD" \
  -v general_manager_pw="$GENERAL_MANAGER_PASSWORD" \
  -v hr_payroll_pw="$HR_PAYROLL_PASSWORD" < setup.sql
```

## 4. Run the Java Demonstration

Run the program to test `addRecord` and `searchRecords` as all four database roles (showing one allowed action and one denied action per role):

```bash
mvn compile exec:java
```

## 5. GitHub Actions Workflow

The workflow in `.github/workflows/test-db.yml` starts a fresh PostgreSQL 18 test database, runs `setup.sql`, and executes the Java demonstration using the `DB_PASSWORD` repository secret (**Settings -> Secrets and variables -> Actions**).