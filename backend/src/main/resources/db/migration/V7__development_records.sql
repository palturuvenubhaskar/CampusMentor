-- Phase 6: student development records (courses, certifications, achievements, internships, projects).

CREATE TABLE student_development_record (
    id                  UUID PRIMARY KEY,
    student_id          UUID         NOT NULL REFERENCES student (id),
    class_section_id    UUID         NOT NULL REFERENCES class_section (id),
    category            VARCHAR(30)  NOT NULL,
    title               VARCHAR(200) NOT NULL,
    organization        VARCHAR(200),
    outcome             VARCHAR(150),
    start_date          DATE,
    end_date            DATE,
    credential_id       VARCHAR(120),
    skills              VARCHAR(300),
    description         VARCHAR(1500),
    published           BOOLEAN      NOT NULL DEFAULT TRUE,
    evidence_file_id    UUID REFERENCES file_metadata (id),
    created_by_user_id  UUID REFERENCES app_user (id),
    created_by_username VARCHAR(60),
    created_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_dev_category CHECK (category IN ('COURSE', 'CERTIFICATION', 'ACHIEVEMENT', 'INTERNSHIP', 'PROJECT')),
    CONSTRAINT ck_dev_dates CHECK (end_date IS NULL OR start_date IS NULL OR end_date >= start_date)
);

CREATE INDEX idx_dev_student_created
    ON student_development_record (student_id, created_at DESC);
CREATE INDEX idx_dev_class_category
    ON student_development_record (class_section_id, category);
