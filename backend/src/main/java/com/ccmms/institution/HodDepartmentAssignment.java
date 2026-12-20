package com.ccmms.institution;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "hod_department_assignment")
public class HodDepartmentAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "department_id", nullable = false)
    private UUID departmentId;

    @Column(name = "hod_user_id", nullable = false)
    private UUID hodUserId;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private Instant assignedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "assigned_by_user_id")
    private UUID assignedByUserId;

    @Column(name = "end_reason", length = 300)
    private String endReason;

    protected HodDepartmentAssignment() {
    }

    public HodDepartmentAssignment(UUID departmentId, UUID hodUserId, UUID assignedByUserId) {
        this.departmentId = departmentId;
        this.hodUserId = hodUserId;
        this.assignedByUserId = assignedByUserId;
        this.assignedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getDepartmentId() {
        return departmentId;
    }

    public UUID getHodUserId() {
        return hodUserId;
    }

    public Instant getAssignedAt() {
        return assignedAt;
    }

    public Instant getEndedAt() {
        return endedAt;
    }

    public void end(String reason) {
        this.endedAt = Instant.now();
        this.endReason = reason;
    }

    public UUID getAssignedByUserId() {
        return assignedByUserId;
    }

    public String getEndReason() {
        return endReason;
    }
}
