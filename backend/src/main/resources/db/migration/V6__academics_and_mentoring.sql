-- Phase 5: academics (D-04, D-08, D-09, D-14) and mentoring (FR-015, private notes isolation).

CREATE TABLE grading_policy (
    id                      UUID PRIMARY KEY,
    pass_minimum_percentage NUMERIC(5, 2) NOT NULL DEFAULT 40.00,
    credit_weighted         BOOLEAN       NOT NULL DEFAULT TRUE,
    rounding_scale          INTEGER       NOT NULL DEFAULT 2,
    rounding_mode           VARCHAR(20)   NOT NULL DEFAULT 'HALF_UP',
    updated_by_user_id      UUID REFERENCES app_user (id),
    updated_at              TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_grading_pass_pct CHECK (pass_minimum_percentage >= 0 AND pass_minimum_percentage <= 100),
    CONSTRAINT ck_grading_scale CHECK (rounding_scale BETWEEN 0 AND 4),
    CONSTRAINT ck_grading_rounding CHECK (rounding_mode IN ('HALF_UP', 'HALF_EVEN', 'DOWN', 'UP'))
);

INSERT INTO grading_policy (id, pass_minimum_percentage, credit_weighted, rounding_scale, rounding_mode)
VALUES ('00000000-0000-0000-0000-000000000001', 40.00, TRUE, 2, 'HALF_UP');

CREATE TABLE grade_band (
    id             UUID PRIMARY KEY,
    policy_id      UUID          NOT NULL REFERENCES grading_policy (id),
    letter_grade   VARCHAR(10)   NOT NULL,
    grade_point    NUMERIC(4, 2) NOT NULL,
    min_percentage NUMERIC(5, 2) NOT NULL,
    max_percentage NUMERIC(5, 2) NOT NULL,
    passing        BOOLEAN       NOT NULL DEFAULT TRUE,
    sort_order     INTEGER       NOT NULL,
    CONSTRAINT uq_grade_band_letter UNIQUE (policy_id, letter_grade),
    CONSTRAINT ck_grade_band_pct CHECK (min_percentage >= 0 AND max_percentage <= 100 AND min_percentage <= max_percentage),
    CONSTRAINT ck_grade_band_point CHECK (grade_point >= 0)
);

INSERT INTO grade_band (id, policy_id, letter_grade, grade_point, min_percentage, max_percentage, passing, sort_order)
VALUES
    ('00000000-0000-0000-0000-000000000101', '00000000-0000-0000-0000-000000000001', 'O',  10.00, 90.00, 100.00, TRUE,  1),
    ('00000000-0000-0000-0000-000000000102', '00000000-0000-0000-0000-000000000001', 'A+',  9.00, 80.00,  89.99, TRUE,  2),
    ('00000000-0000-0000-0000-000000000103', '00000000-0000-0000-0000-000000000001', 'A',   8.00, 70.00,  79.99, TRUE,  3),
    ('00000000-0000-0000-0000-000000000104', '00000000-0000-0000-0000-000000000001', 'B+',  7.00, 60.00,  69.99, TRUE,  4),
    ('00000000-0000-0000-0000-000000000105', '00000000-0000-0000-0000-000000000001', 'B',   6.00, 50.00,  59.99, TRUE,  5),
    ('00000000-0000-0000-0000-000000000106', '00000000-0000-0000-0000-000000000001', 'C',   5.00, 45.00,  49.99, TRUE,  6),
    ('00000000-0000-0000-0000-000000000107', '00000000-0000-0000-0000-000000000001', 'P',   4.00, 40.00,  44.99, TRUE,  7),
    ('00000000-0000-0000-0000-000000000108', '00000000-0000-0000-0000-000000000001', 'F',   0.00,  0.00,  39.99, FALSE, 8);

CREATE TABLE subject_offering (
    id                 UUID PRIMARY KEY,
    class_section_id   UUID          NOT NULL REFERENCES class_section (id),
    subject_id         UUID          NOT NULL REFERENCES subject (id),
    credits            NUMERIC(4, 1) NOT NULL,
    created_by_user_id UUID REFERENCES app_user (id),
    created_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_subject_offering_class_subject UNIQUE (class_section_id, subject_id),
    CONSTRAINT ck_subject_offering_credits CHECK (credits >= 0)
);

CREATE INDEX idx_subject_offering_class
    ON subject_offering (class_section_id);

CREATE TABLE exam (
    id                   UUID PRIMARY KEY,
    subject_offering_id  UUID          NOT NULL REFERENCES subject_offering (id),
    name                 VARCHAR(120)  NOT NULL,
    exam_type            VARCHAR(30)   NOT NULL,
    max_marks            NUMERIC(6, 2) NOT NULL,
    weightage_percent    NUMERIC(5, 2) NOT NULL DEFAULT 100.00,
    exam_date            DATE,
    verification_status  VARCHAR(30)   NOT NULL DEFAULT 'DRAFT',
    submitted_by_user_id UUID REFERENCES app_user (id),
    submitted_at         TIMESTAMPTZ,
    verified_by_user_id  UUID REFERENCES app_user (id),
    verified_by_username VARCHAR(60),
    verified_at          TIMESTAMPTZ,
    verification_remarks VARCHAR(1000),
    created_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_exam_offering_name UNIQUE (subject_offering_id, name),
    CONSTRAINT ck_exam_max_marks CHECK (max_marks > 0),
    CONSTRAINT ck_exam_weightage CHECK (weightage_percent > 0 AND weightage_percent <= 100),
    CONSTRAINT ck_exam_type CHECK (exam_type IN ('INTERNAL', 'ASSIGNMENT', 'LAB', 'SEMESTER_EXAM')),
    CONSTRAINT ck_exam_verification_status CHECK (verification_status IN ('DRAFT', 'SUBMITTED', 'VERIFIED', 'RETURNED'))
);

CREATE INDEX idx_exam_offering
    ON exam (subject_offering_id, created_at);

CREATE TABLE mark_record (
    id                 UUID PRIMARY KEY,
    exam_id            UUID NOT NULL REFERENCES exam (id),
    student_id         UUID NOT NULL REFERENCES student (id),
    marks_obtained     NUMERIC(6, 2),
    absent             BOOLEAN     NOT NULL DEFAULT FALSE,
    remarks            VARCHAR(300),
    entered_by_user_id UUID REFERENCES app_user (id),
    updated_by_user_id UUID REFERENCES app_user (id),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_mark_record_exam_student UNIQUE (exam_id, student_id),
    CONSTRAINT ck_mark_non_negative CHECK (marks_obtained IS NULL OR marks_obtained >= 0)
);

CREATE INDEX idx_mark_record_student
    ON mark_record (student_id);

CREATE TABLE mark_audit (
    id              UUID PRIMARY KEY,
    exam_id         UUID NOT NULL REFERENCES exam (id),
    student_id      UUID NOT NULL REFERENCES student (id),
    previous_marks  NUMERIC(6, 2),
    previous_absent BOOLEAN,
    new_marks       NUMERIC(6, 2),
    new_absent      BOOLEAN     NOT NULL,
    actor_user_id   UUID REFERENCES app_user (id),
    actor_username  VARCHAR(60),
    reason          VARCHAR(500),
    changed_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_mark_audit_exam
    ON mark_audit (exam_id, changed_at DESC);
CREATE INDEX idx_mark_audit_student
    ON mark_audit (student_id, changed_at DESC);

CREATE TABLE semester_result (
    id               UUID PRIMARY KEY,
    student_id       UUID          NOT NULL REFERENCES student (id),
    class_section_id UUID          NOT NULL REFERENCES class_section (id),
    sgpa             NUMERIC(5, 4),
    total_credits    NUMERIC(6, 1) NOT NULL DEFAULT 0,
    earned_credits   NUMERIC(6, 1) NOT NULL DEFAULT 0,
    backlog_count    INTEGER       NOT NULL DEFAULT 0,
    published        BOOLEAN       NOT NULL DEFAULT FALSE,
    calculated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_semester_result_student_class UNIQUE (student_id, class_section_id)
);

CREATE TABLE backlog_record (
    id                  UUID PRIMARY KEY,
    student_id          UUID        NOT NULL REFERENCES student (id),
    class_section_id    UUID        NOT NULL REFERENCES class_section (id),
    subject_offering_id UUID        NOT NULL REFERENCES subject_offering (id),
    status              VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    remarks             VARCHAR(500),
    recorded_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    cleared_at          TIMESTAMPTZ,
    CONSTRAINT uq_backlog_student_offering UNIQUE (student_id, subject_offering_id),
    CONSTRAINT ck_backlog_status CHECK (status IN ('OPEN', 'CLEARED'))
);

CREATE INDEX idx_backlog_student
    ON backlog_record (student_id, status);

CREATE TABLE mentoring_session (
    id                  UUID PRIMARY KEY,
    student_id          UUID          NOT NULL REFERENCES student (id),
    class_section_id    UUID          NOT NULL REFERENCES class_section (id),
    mentor_user_id      UUID          NOT NULL REFERENCES app_user (id),
    mentor_username     VARCHAR(60)   NOT NULL,
    session_date        DATE          NOT NULL,
    meeting_type        VARCHAR(30)   NOT NULL,
    discussion_summary  VARCHAR(2000) NOT NULL,
    internal_notes      VARCHAR(2000),
    student_action_plan VARCHAR(2000),
    share_with_student  BOOLEAN       NOT NULL DEFAULT TRUE,
    follow_up_date      DATE,
    status              VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
    created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_mentoring_type CHECK (meeting_type IN ('IN_PERSON', 'PHONE', 'VIDEO', 'GROUP')),
    CONSTRAINT ck_mentoring_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX idx_mentoring_student_date
    ON mentoring_session (student_id, session_date DESC);
CREATE INDEX idx_mentoring_class_followup
    ON mentoring_session (class_section_id, status, follow_up_date);

CREATE TABLE mentoring_action_item (
    id           UUID PRIMARY KEY,
    session_id   UUID         NOT NULL REFERENCES mentoring_session (id),
    student_id   UUID         NOT NULL REFERENCES student (id),
    title        VARCHAR(250) NOT NULL,
    due_date     DATE,
    status       VARCHAR(20)  NOT NULL DEFAULT 'OPEN',
    completed_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_action_item_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX idx_mentoring_action_session
    ON mentoring_action_item (session_id, created_at ASC);
CREATE INDEX idx_mentoring_action_student
    ON mentoring_action_item (student_id, status);
