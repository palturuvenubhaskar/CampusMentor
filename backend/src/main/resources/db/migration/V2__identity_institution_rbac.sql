-- Phase 1: identity, institution setup, and class-mentor assignment.

CREATE TABLE app_user (
    id                   UUID PRIMARY KEY,
    username             VARCHAR(60)  NOT NULL,
    password_hash        VARCHAR(100) NOT NULL,
    full_name            VARCHAR(150) NOT NULL,
    email                VARCHAR(200),
    role                 VARCHAR(30)  NOT NULL,
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    must_change_password BOOLEAN      NOT NULL DEFAULT FALSE,
    credential_version   INTEGER      NOT NULL DEFAULT 0,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_app_user_username UNIQUE (username),
    CONSTRAINT ck_app_user_role CHECK (role IN ('ADMIN', 'HOD', 'CLASS_MENTOR', 'STUDENT'))
);

CREATE TABLE department (
    id         UUID PRIMARY KEY,
    code       VARCHAR(20)  NOT NULL,
    name       VARCHAR(150) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_department_code UNIQUE (code)
);

CREATE TABLE branch (
    id            UUID PRIMARY KEY,
    department_id UUID         NOT NULL REFERENCES department (id),
    code          VARCHAR(20)  NOT NULL,
    name          VARCHAR(150) NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_branch_department_code UNIQUE (department_id, code)
);

CREATE TABLE academic_year (
    id         UUID PRIMARY KEY,
    name       VARCHAR(40) NOT NULL,
    start_date DATE        NOT NULL,
    end_date   DATE        NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_academic_year_name UNIQUE (name),
    CONSTRAINT ck_academic_year_dates CHECK (end_date > start_date)
);

CREATE TABLE semester (
    id               UUID PRIMARY KEY,
    academic_year_id UUID        NOT NULL REFERENCES academic_year (id),
    number           INTEGER     NOT NULL,
    active           BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_semester_year_number UNIQUE (academic_year_id, number),
    CONSTRAINT ck_semester_number CHECK (number BETWEEN 1 AND 12)
);

CREATE TABLE batch (
    id         UUID PRIMARY KEY,
    name       VARCHAR(60) NOT NULL,
    start_year INTEGER     NOT NULL,
    end_year   INTEGER     NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_batch_name UNIQUE (name),
    CONSTRAINT ck_batch_years CHECK (end_year > start_year)
);

CREATE TABLE subject (
    id            UUID PRIMARY KEY,
    department_id UUID REFERENCES department (id),
    code          VARCHAR(20)   NOT NULL,
    name          VARCHAR(150)  NOT NULL,
    credits       NUMERIC(4, 1) NOT NULL DEFAULT 0,
    active        BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_subject_code UNIQUE (code),
    CONSTRAINT ck_subject_credits CHECK (credits >= 0)
);

CREATE TABLE faculty_profile (
    id            UUID PRIMARY KEY,
    user_id       UUID        NOT NULL REFERENCES app_user (id),
    employee_code VARCHAR(30) NOT NULL,
    designation   VARCHAR(100),
    department_id UUID        NOT NULL REFERENCES department (id),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_faculty_profile_user UNIQUE (user_id),
    CONSTRAINT uq_faculty_profile_employee_code UNIQUE (employee_code)
);

CREATE TABLE section (
    id            UUID PRIMARY KEY,
    branch_id     UUID        NOT NULL REFERENCES branch (id),
    year_of_study INTEGER     NOT NULL,
    name          VARCHAR(20) NOT NULL,
    active        BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_section_branch_year_name UNIQUE (branch_id, year_of_study, name),
    CONSTRAINT ck_section_year_of_study CHECK (year_of_study BETWEEN 1 AND 6)
);

CREATE TABLE class_section (
    id          UUID PRIMARY KEY,
    section_id  UUID         NOT NULL REFERENCES section (id),
    semester_id UUID         NOT NULL REFERENCES semester (id),
    batch_id    UUID         NOT NULL REFERENCES batch (id),
    name        VARCHAR(120) NOT NULL,
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_class_section_combination UNIQUE (section_id, semester_id, batch_id)
);

CREATE TABLE hod_department_assignment (
    id                  UUID PRIMARY KEY,
    department_id       UUID        NOT NULL REFERENCES department (id),
    hod_user_id         UUID        NOT NULL REFERENCES app_user (id),
    assigned_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at            TIMESTAMPTZ,
    assigned_by_user_id UUID REFERENCES app_user (id),
    end_reason          VARCHAR(300)
);

CREATE UNIQUE INDEX uq_hod_active_department
    ON hod_department_assignment (department_id) WHERE ended_at IS NULL;
CREATE UNIQUE INDEX uq_hod_active_user
    ON hod_department_assignment (hod_user_id) WHERE ended_at IS NULL;
CREATE INDEX idx_hod_history_department
    ON hod_department_assignment (department_id, assigned_at DESC);

CREATE TABLE class_mentor_assignment (
    id                  UUID PRIMARY KEY,
    class_section_id    UUID        NOT NULL REFERENCES class_section (id),
    mentor_user_id      UUID        NOT NULL REFERENCES app_user (id),
    assigned_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at            TIMESTAMPTZ,
    assigned_by_user_id UUID REFERENCES app_user (id),
    end_reason          VARCHAR(300)
);

-- D-02: exactly one active class per mentor and one active mentor per class.
CREATE UNIQUE INDEX uq_mentor_active_class
    ON class_mentor_assignment (class_section_id) WHERE ended_at IS NULL;
CREATE UNIQUE INDEX uq_mentor_active_user
    ON class_mentor_assignment (mentor_user_id) WHERE ended_at IS NULL;
CREATE INDEX idx_mentor_history_class
    ON class_mentor_assignment (class_section_id, assigned_at DESC);

CREATE TABLE audit_log (
    id             UUID PRIMARY KEY,
    actor_user_id  UUID,
    actor_username VARCHAR(60),
    action         VARCHAR(80) NOT NULL,
    target_type    VARCHAR(60) NOT NULL,
    target_id      VARCHAR(80) NOT NULL,
    before_state   TEXT,
    after_state    TEXT,
    reason         VARCHAR(500),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_log_created_at
    ON audit_log (created_at DESC);
CREATE INDEX idx_audit_log_target
    ON audit_log (target_type, target_id, created_at DESC);
