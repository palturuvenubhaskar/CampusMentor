package com.ccmms.academics;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;

/**
 * Pure grading calculation engine driven strictly by Admin-configured rules (D-14).
 * Never hard-codes letter grades, grade points, pass thresholds, or rounding behavior.
 */
public final class GradingCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final MathContext INTERMEDIATE = new MathContext(12, RoundingMode.HALF_UP);

    private GradingCalculator() {
    }

    public record GradeBandSpec(
            String letterGrade,
            BigDecimal gradePoint,
            BigDecimal minPercentage,
            BigDecimal maxPercentage,
            boolean passing,
            int sortOrder) {
    }

    public record GradingPolicySpec(
            BigDecimal passMinimumPercentage,
            boolean creditWeighted,
            int roundingScale,
            PolicyRoundingMode roundingMode,
            List<GradeBandSpec> bands) {
    }

    public record ComponentScore(
            BigDecimal marksObtained,
            BigDecimal maxMarks,
            BigDecimal weightagePercent,
            boolean absent) {
    }

    public record SubjectOutcome(
            boolean evaluated,
            BigDecimal credits,
            BigDecimal percentage,
            String letterGrade,
            BigDecimal gradePoint,
            boolean passed) {
    }

    public record GpaSummary(
            BigDecimal gpa,
            BigDecimal totalCredits,
            BigDecimal earnedCredits,
            int backlogCount,
            int evaluatedSubjects) {
    }

    public static SubjectOutcome evaluateSubject(
            BigDecimal credits, List<ComponentScore> scores, GradingPolicySpec policy) {
        List<ComponentScore> scored = scores.stream()
                .filter(s -> s.absent() || s.marksObtained() != null)
                .toList();
        if (scored.isEmpty()) {
            return new SubjectOutcome(false, credits, null, null, null, false);
        }

        BigDecimal weightedScoreSum = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        boolean anyAbsent = false;

        for (ComponentScore score : scored) {
            if (score.maxMarks() == null || score.maxMarks().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal weight = score.weightagePercent() == null
                    || score.weightagePercent().compareTo(BigDecimal.ZERO) <= 0
                    ? BigDecimal.ONE
                    : score.weightagePercent();
            BigDecimal componentPct;
            if (score.absent()) {
                anyAbsent = true;
                componentPct = BigDecimal.ZERO;
            } else {
                componentPct = score.marksObtained()
                        .divide(score.maxMarks(), INTERMEDIATE)
                        .multiply(HUNDRED, INTERMEDIATE);
            }
            weightedScoreSum = weightedScoreSum.add(componentPct.multiply(weight, INTERMEDIATE));
            totalWeight = totalWeight.add(weight);
        }

        if (totalWeight.compareTo(BigDecimal.ZERO) <= 0) {
            return new SubjectOutcome(false, credits, null, null, null, false);
        }

        BigDecimal percentage = weightedScoreSum
                .divide(totalWeight, 2, policy.roundingMode().toRoundingMode());

        boolean meetsMinimum = !anyAbsent && percentage.compareTo(policy.passMinimumPercentage()) >= 0;
        GradeBandSpec band = resolveBand(percentage, meetsMinimum, policy.bands());
        boolean passed = meetsMinimum && band.passing();

        return new SubjectOutcome(
                true,
                credits,
                percentage,
                band.letterGrade(),
                band.gradePoint(),
                passed);
    }

    public static GpaSummary summarizeSubjects(List<SubjectOutcome> outcomes, GradingPolicySpec policy) {
        List<SubjectOutcome> evaluated = outcomes.stream()
                .filter(SubjectOutcome::evaluated)
                .toList();
        if (evaluated.isEmpty()) {
            return new GpaSummary(null, BigDecimal.ZERO, BigDecimal.ZERO, 0, 0);
        }

        BigDecimal totalCredits = BigDecimal.ZERO;
        BigDecimal earnedCredits = BigDecimal.ZERO;
        BigDecimal weightedPointSum = BigDecimal.ZERO;
        BigDecimal unweightedPointSum = BigDecimal.ZERO;
        int backlogCount = 0;

        for (SubjectOutcome outcome : evaluated) {
            BigDecimal credits = outcome.credits() == null ? BigDecimal.ZERO : outcome.credits();
            BigDecimal gp = outcome.gradePoint() == null ? BigDecimal.ZERO : outcome.gradePoint();
            totalCredits = totalCredits.add(credits);
            if (outcome.passed()) {
                earnedCredits = earnedCredits.add(credits);
            } else {
                backlogCount++;
            }
            weightedPointSum = weightedPointSum.add(credits.multiply(gp, INTERMEDIATE));
            unweightedPointSum = unweightedPointSum.add(gp);
        }

        RoundingMode rm = policy.roundingMode().toRoundingMode();
        BigDecimal gpa;
        if (policy.creditWeighted() && totalCredits.compareTo(BigDecimal.ZERO) > 0) {
            gpa = weightedPointSum.divide(totalCredits, policy.roundingScale(), rm);
        } else {
            gpa = unweightedPointSum.divide(
                    BigDecimal.valueOf(evaluated.size()), policy.roundingScale(), rm);
        }

        return new GpaSummary(gpa, totalCredits, earnedCredits, backlogCount, evaluated.size());
    }

    private static GradeBandSpec resolveBand(
            BigDecimal percentage, boolean meetsMinimum, List<GradeBandSpec> bands) {
        if (bands.isEmpty()) {
            throw new IllegalStateException("No grading bands are configured");
        }
        if (!meetsMinimum) {
            return bands.stream()
                    .filter(b -> !b.passing())
                    .min(Comparator.comparingInt(GradeBandSpec::sortOrder))
                    .orElseGet(() -> bands.stream()
                            .min(Comparator.comparing(GradeBandSpec::gradePoint))
                            .orElseThrow());
        }

        return bands.stream()
                .filter(b -> b.passing()
                        && percentage.compareTo(b.minPercentage()) >= 0
                        && percentage.compareTo(b.maxPercentage()) <= 0)
                .min(Comparator.comparingInt(GradeBandSpec::sortOrder))
                .orElseGet(() -> bands.stream()
                        .filter(b -> b.passing() && percentage.compareTo(b.minPercentage()) >= 0)
                        .max(Comparator.comparing(GradeBandSpec::minPercentage))
                        .orElseGet(() -> bands.stream()
                                .filter(b -> !b.passing())
                                .min(Comparator.comparingInt(GradeBandSpec::sortOrder))
                                .orElse(bands.get(bands.size() - 1))));
    }
}
