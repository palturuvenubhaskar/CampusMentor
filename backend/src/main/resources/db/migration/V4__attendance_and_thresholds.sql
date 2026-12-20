-- Phase 3: daily class attendance (D-01), attendance audit, and configurable thresholds (D-13).

CREATE TABLE attendance_policy (
    id                     UUID PRIMARY KEY,
    semester_id            UUID          REFERENCES semester (id),
    min_attendance_percent NUMERIC(5, 2) NOT NULL DEFAULT 75.00,
    updated_by_user_id     UUID          REFERENCES app_user (id),
    updated_at             TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_attendance_policy_percent
        CHECK (min_attendance_percent >= 0 AND min_attendance_percent <= 100)
);

CREATE UNIQUE INDEX uq_attendance_policy_institution
    ON attendance_policy ((semester_id IS NULL)) WHERE semester_id IS NULL;
CREATE UNIQUE INDEX uq_attendance_policy_semester
    ON attendance_policy (semester_id) WHERE semester_id IS NOT NULL;

INSERT INTO attendance_policy (id, semester_id, min_attendance_percent)
VALUES ('00000000-0000-0000-0000-000000000001', NULL, 75.00);

CREATE TABLE attendance_record (
    id                 UUID PRIMARY KEY,
    student_id         UUID        NOT NULL REFERENCES student (id),
    class_section_id   UUID        NOT NULL REFERENCES class_section (id),
    attendance_date    DATE        NOT NULL,
    status             VARCHAR(1)  NOT NULL,
    marked_by_user_id  UUID        REFERENCES app_user (id),
    marked_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by_user_id UUID        REFERENCES app_user (id),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_attendance_student_class_date UNIQUE (student_id, class_section_id, attendance_date),
    CONSTRAINT ck_attendance_status CHECK (status IN ('P', 'A', 'L', 'H'))
);

CREATE INDEX idx_attendance_class_date
    ON attendance_record (class_section_id, attendance_date);
CREATE INDEX idx_attendance_student_date
    ON attendance_record (student_id, attendance_date DESC);

CREATE TABLE attendance_audit (
    id               UUID PRIMARY KEY,
    student_id       UUID        NOT NULL REFERENCES student (id),
    class_section_id UUID        NOT NULL REFERENCES class_section (id),
    attendance_date  DATE        NOT NULL,
    actor_user_id    UUID        REFERENCES app_user (id),
    actor_username   VARCHAR(60),
    previous_status  VARCHAR(1),
    new_status       VARCHAR(1),
    reason           VARCHAR(500),
    changed_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_attendance_audit_prev
        CHECK (previous_status IS NULL OR previous_status IN ('P', 'A', 'L', 'H')),
    CONSTRAINT ck_attendance_audit_new
        CHECK (new_status IS NULL OR new_status IN ('P', 'A', 'L', 'H'))
);

CREATE INDEX idx_attendance_audit_class_date
    ON attendance_audit (class_section_id, attendance_date, changed_at DESC);
CREATE INDEX idx_attendance_audit_student
    ON attendance_audit (student_id, changed_at DESC);
