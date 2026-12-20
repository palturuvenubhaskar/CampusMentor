-- Phase 2: students, guardians, immutable enrollment history (D-05), and document metadata.

CREATE TABLE student (
    id               UUID PRIMARY KEY,
    user_id          UUID         NOT NULL REFERENCES app_user (id),
    admission_number VARCHAR(40)  NOT NULL,
    full_name        VARCHAR(150) NOT NULL,
    date_of_birth    DATE,
    gender           VARCHAR(30),
    phone            VARCHAR(30),
    email            VARCHAR(200),
    address          VARCHAR(500),
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_student_user UNIQUE (user_id),
    CONSTRAINT uq_student_admission_number UNIQUE (admission_number),
    CONSTRAINT ck_student_dob CHECK (date_of_birth IS NULL OR date_of_birth <= CURRENT_DATE)
);

CREATE INDEX idx_student_full_name
    ON student (full_name);

CREATE TABLE guardian (
    id           UUID PRIMARY KEY,
    student_id   UUID         NOT NULL REFERENCES student (id),
    name         VARCHAR(150) NOT NULL,
    relationship VARCHAR(50)  NOT NULL,
    phone        VARCHAR(30),
    email        VARCHAR(200),
    is_primary   BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_guardian_student
    ON guardian (student_id);

CREATE TABLE student_enrollment (
    id                  UUID PRIMARY KEY,
    student_id          UUID        NOT NULL REFERENCES student (id),
    class_section_id    UUID        NOT NULL REFERENCES class_section (id),
    roll_number         VARCHAR(40) NOT NULL,
    started_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_at            TIMESTAMPTZ,
    enrolled_by_user_id UUID REFERENCES app_user (id),
    end_reason          VARCHAR(300),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- D-05: at most one active enrollment per student, and unique roll number per active class roster.
CREATE UNIQUE INDEX uq_enrollment_active_student
    ON student_enrollment (student_id) WHERE ended_at IS NULL;
CREATE UNIQUE INDEX uq_enrollment_active_class_roll
    ON student_enrollment (class_section_id, roll_number) WHERE ended_at IS NULL;
CREATE INDEX idx_enrollment_student_history
    ON student_enrollment (student_id, started_at DESC);
CREATE INDEX idx_enrollment_class_active
    ON student_enrollment (class_section_id, roll_number) WHERE ended_at IS NULL;

CREATE TABLE student_document (
    id                    UUID PRIMARY KEY,
    student_id            UUID         NOT NULL REFERENCES student (id),
    category              VARCHAR(60)  NOT NULL,
    original_filename     VARCHAR(255) NOT NULL,
    object_key            VARCHAR(255) NOT NULL,
    content_type          VARCHAR(120) NOT NULL,
    size_bytes            BIGINT       NOT NULL,
    uploaded_by_user_id   UUID REFERENCES app_user (id),
    uploaded_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    access_classification VARCHAR(40)  NOT NULL DEFAULT 'PRIVATE',
    CONSTRAINT ck_student_document_size CHECK (size_bytes >= 0)
);

CREATE INDEX idx_student_document_student
    ON student_document (student_id, uploaded_at DESC);
