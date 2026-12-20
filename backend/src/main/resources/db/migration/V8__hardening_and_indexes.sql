-- Phase 7: performance indexes for real query patterns (reporting, pilot metrics, audit filters).

CREATE INDEX idx_backlog_class_status
    ON backlog_record (class_section_id, status);

CREATE INDEX idx_audit_log_action_created
    ON audit_log (action, created_at DESC);

CREATE INDEX idx_semester_result_class
    ON semester_result (class_section_id, published);

CREATE INDEX idx_leave_status_reviewed
    ON leave_request (status, reviewed_at);
