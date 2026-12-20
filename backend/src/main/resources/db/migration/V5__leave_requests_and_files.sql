-- Phase 4: private file metadata and leave management with explicit conflict resolution (D-07).

CREATE TABLE file_metadata (
    id                    UUID PRIMARY KEY,
    owner_student_id      UUID         REFERENCES student (id),
    category              VARCHAR(60)  NOT NULL,
    original_filename     VARCHAR(255) NOT NULL,
    object_key            VARCHAR(255) NOT NULL UNIQUE,
    content_type          VARCHAR(120) NOT NULL,
    size_bytes            BIGINT       NOT NULL,
    uploaded_by_user_id   UUID         REFERENCES app_user (id),
    uploaded_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    access_classification VARCHAR(40)  NOT NULL DEFAULT 'PRIVATE',
    CONSTRAINT ck_file_metadata_size CHECK (size_bytes > 0)
);

CREATE INDEX idx_file_metadata_student
    ON file_metadata (owner_student_id, uploaded_at DESC);

CREATE TABLE leave_request (
    id                    UUID PRIMARY KEY,
    student_id            UUID          NOT NULL REFERENCES student (id),
    class_section_id      UUID          NOT NULL REFERENCES class_section (id),
    start_date            DATE          NOT NULL,
    end_date              DATE          NOT NULL,
    reason                VARCHAR(1000) NOT NULL,
    supporting_file_id    UUID          REFERENCES file_metadata (id),
    status                VARCHAR(20)   NOT NULL,
    reviewed_by_user_id   UUID          REFERENCES app_user (id),
    reviewed_by_username  VARCHAR(60),
    reviewed_at           TIMESTAMPTZ,
    reviewer_remarks      VARCHAR(1000),
    cancelled_by_user_id  UUID          REFERENCES app_user (id),
    cancelled_by_username VARCHAR(60),
    cancelled_at          TIMESTAMPTZ,
    cancellation_reason   VARCHAR(500),
    created_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_leave_dates CHECK (end_date >= start_date),
    CONSTRAINT ck_leave_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED'))
);

CREATE INDEX idx_leave_student_dates
    ON leave_request (student_id, start_date DESC);
CREATE INDEX idx_leave_class_status
    ON leave_request (class_section_id, status, created_at DESC);
CREATE INDEX idx_leave_student_overlap
    ON leave_request (student_id, start_date, end_date);

CREATE TABLE leave_decision_history (
    id               UUID PRIMARY KEY,
    leave_request_id UUID          NOT NULL REFERENCES leave_request (id),
    action           VARCHAR(40)   NOT NULL,
    previous_status  VARCHAR(20),
    new_status       VARCHAR(20)   NOT NULL,
    actor_user_id    UUID          REFERENCES app_user (id),
    actor_username   VARCHAR(60),
    remarks          VARCHAR(1000),
    acted_at         TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_leave_history_action
        CHECK (action IN ('SUBMITTED', 'APPROVED', 'REJECTED', 'CONFLICT_RESOLVED', 'DATES_MODIFIED', 'CANCELLED'))
);

CREATE INDEX idx_leave_history_request
    ON leave_decision_history (leave_request_id, acted_at ASC);

CREATE TABLE leave_attendance_conflict (
    id                   UUID PRIMARY KEY,
    leave_request_id     UUID        NOT NULL REFERENCES leave_request (id),
    student_id           UUID        NOT NULL REFERENCES student (id),
    class_section_id     UUID        NOT NULL REFERENCES class_section (id),
    conflict_date        DATE        NOT NULL,
    existing_status      VARCHAR(1)  NOT NULL,
    resolution           VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    resolved_by_user_id  UUID        REFERENCES app_user (id),
    resolved_by_username VARCHAR(60),
    resolution_reason    VARCHAR(500),
    resolved_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_leave_conflict_request_date UNIQUE (leave_request_id, conflict_date),
    CONSTRAINT ck_leave_conflict_existing CHECK (existing_status IN ('P', 'A', 'L', 'H')),
    CONSTRAINT ck_leave_conflict_resolution CHECK (resolution IN ('PENDING', 'REPLACE_WITH_L', 'KEEP_EXISTING', 'CANCELLED'))
);

CREATE INDEX idx_leave_conflict_class_resolution
    ON leave_attendance_conflict (class_section_id, resolution, conflict_date);
