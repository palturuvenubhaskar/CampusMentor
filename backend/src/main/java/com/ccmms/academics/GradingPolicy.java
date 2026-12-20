package com.ccmms.academics;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "grading_policy")
public class GradingPolicy {

    public static final UUID DEFAULT_POLICY_ID =
            UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Id
    private UUID id;

    @Column(name = "pass_minimum_percentage", nullable = false, precision = 5, scale = 2)
    private BigDecimal passMinimumPercentage;

    @Column(name = "credit_weighted", nullable = false)
    private boolean creditWeighted;

    @Column(name = "rounding_scale", nullable = false)
    private int roundingScale;

    @Enumerated(EnumType.STRING)
    @Column(name = "rounding_mode", nullable = false, length = 20)
    private PolicyRoundingMode roundingMode;

    @Column(name = "updated_by_user_id")
    private UUID updatedByUserId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected GradingPolicy() {
    }

    public void updateRules(
            BigDecimal passMinimumPercentage,
            boolean creditWeighted,
            int roundingScale,
            PolicyRoundingMode roundingMode,
            UUID updatedByUserId) {
        this.passMinimumPercentage = passMinimumPercentage;
        this.creditWeighted = creditWeighted;
        this.roundingScale = roundingScale;
        this.roundingMode = roundingMode;
        this.updatedByUserId = updatedByUserId;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public BigDecimal getPassMinimumPercentage() {
        return passMinimumPercentage;
    }

    public boolean isCreditWeighted() {
        return creditWeighted;
    }

    public int getRoundingScale() {
        return roundingScale;
    }

    public PolicyRoundingMode getRoundingMode() {
        return roundingMode;
    }

    public UUID getUpdatedByUserId() {
        return updatedByUserId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
