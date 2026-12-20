package com.ccmms.attendance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "attendance_policy")
public class AttendancePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "semester_id")
    private UUID semesterId;

    @Column(name = "min_attendance_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal minAttendancePercent;

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected AttendancePolicy() {
    }

    public AttendancePolicy(UUID semesterId, BigDecimal minAttendancePercent, UUID updatedByUserId) {
        this.semesterId = semesterId;
        this.minAttendancePercent = minAttendancePercent;
        this.updatedByUserId = updatedByUserId;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getSemesterId() {
        return semesterId;
    }

    public BigDecimal getMinAttendancePercent() {
        return minAttendancePercent;
    }

    public void updateThreshold(BigDecimal minAttendancePercent, UUID updatedByUserId) {
        this.minAttendancePercent = minAttendancePercent;
        this.updatedByUserId = updatedByUserId;
        this.updatedAt = Instant.now();
    }

    public UUID getUpdatedByUserId() {
        return updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
