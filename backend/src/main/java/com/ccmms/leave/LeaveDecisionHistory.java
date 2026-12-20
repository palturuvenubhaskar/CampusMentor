package com.ccmms.leave;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "leave_decision_history")
public class LeaveDecisionHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "leave_request_id", nullable = false)
    private UUID leaveRequestId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private LeaveDecisionAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 20)
    private LeaveStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private LeaveStatus newStatus;

    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(name = "actor_username", length = 60)
    private String actorUsername;

    @Column(length = 1000)
    private String remarks;

    @Column(name = "acted_at", nullable = false)
    private Instant actedAt = Instant.now();

    protected LeaveDecisionHistory() {
    }

    public LeaveDecisionHistory(
            UUID leaveRequestId,
            LeaveDecisionAction action,
            LeaveStatus previousStatus,
            LeaveStatus newStatus,
            UUID actorUserId,
            String actorUsername,
            String remarks) {
        this.leaveRequestId = leaveRequestId;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.actorUserId = actorUserId;
        this.actorUsername = actorUsername;
        this.remarks = remarks;
        this.actedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getLeaveRequestId() {
        return leaveRequestId;
    }

    public LeaveDecisionAction getAction() {
        return action;
    }

    public LeaveStatus getPreviousStatus() {
        return previousStatus;
    }

    public LeaveStatus getNewStatus() {
        return newStatus;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getActorUsername() {
        return actorUsername;
    }

    public String getRemarks() {
        return remarks;
    }

    public Instant getActedAt() {
        return actedAt;
    }
}
