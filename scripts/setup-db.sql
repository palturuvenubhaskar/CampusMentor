-- Local development database setup for CCMMS.
-- Run as a PostgreSQL superuser:
--   & 'C:\Program Files\PostgreSQL\16\bin\psql.exe' -U postgres -h localhost -f scripts/setup-db.sql
--
-- Creates the dev role and the dev/test databases used by application.yml and
-- application-test.yml defaults. The password is for local development only;
-- production deployments supply credentials through environment variables.

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'mentor') THEN
        CREATE ROLE mentor LOGIN PASSWORD 'mentor_dev_password';
    ELSE
        ALTER ROLE mentor WITH LOGIN PASSWORD 'mentor_dev_password';
    END IF;
END
$$;

SELECT 'CREATE DATABASE mentor OWNER mentor'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'mentor')\gexec

SELECT 'CREATE DATABASE mentor_test OWNER mentor'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'mentor_test')\gexec
