package com.ccmms.academics;

import static org.assertj.core.api.Assertions.assertThat;

import com.ccmms.academics.GradingCalculator.ComponentScore;
import com.ccmms.academics.GradingCalculator.GpaSummary;
import com.ccmms.academics.GradingCalculator.GradeBandSpec;
import com.ccmms.academics.GradingCalculator.GradingPolicySpec;
import com.ccmms.academics.GradingCalculator.SubjectOutcome;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class GradingCalculatorTest {

    @Test
    void customNonDefaultScaleCreditWeightingAndRoundingDriveAllCalculations() {
        // Non-default 5-point Australian-style scale with 50% pass threshold and DOWN rounding to 1 decimal place
        GradingPolicySpec customPolicy = new GradingPolicySpec(
                new BigDecimal("50.00"),
                true,
                1,
                PolicyRoundingMode.DOWN,
                List.of(
                        new GradeBandSpec("HD", new BigDecimal("7.00"), new BigDecimal("85.00"), new BigDecimal("100.00"), true, 1),
                        new GradeBandSpec("D", new BigDecimal("6.00"), new BigDecimal("75.00"), new BigDecimal("84.99"), true, 2),
                        new GradeBandSpec("CR", new BigDecimal("5.00"), new BigDecimal("65.00"), new BigDecimal("74.99"), true, 3),
                        new GradeBandSpec("PS", new BigDecimal("4.00"), new BigDecimal("50.00"), new BigDecimal("64.99"), true, 4),
                        new GradeBandSpec("NN", new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("49.99"), false, 5)));

        // Subject 1 (4 credits): 30% internal (27/30 -> 90%) + 70% end-sem (56/70 -> 80%) = 83% -> D (6.00)
        SubjectOutcome sub1 = GradingCalculator.evaluateSubject(
                new BigDecimal("4.0"),
                List.of(
                        new ComponentScore(new BigDecimal("27"), new BigDecimal("30"), new BigDecimal("30"), false),
                        new ComponentScore(new BigDecimal("56"), new BigDecimal("70"), new BigDecimal("70"), false)),
                customPolicy);
        assertThat(sub1.evaluated()).isTrue();
        assertThat(sub1.percentage()).isEqualByComparingTo("83.00");
        assertThat(sub1.letterGrade()).isEqualTo("D");
        assertThat(sub1.gradePoint()).isEqualByComparingTo("6.00");
        assertThat(sub1.passed()).isTrue();

        // Subject 2 (2 credits): 45/100 = 45% -> fails custom 50% threshold -> NN (0.00), backlog!
        SubjectOutcome sub2 = GradingCalculator.evaluateSubject(
                new BigDecimal("2.0"),
                List.of(new ComponentScore(new BigDecimal("45"), new BigDecimal("100"), new BigDecimal("100"), false)),
                customPolicy);
        assertThat(sub2.letterGrade()).isEqualTo("NN");
        assertThat(sub2.passed()).isFalse();

        // Credit-weighted SGPA: (4 * 6.0 + 2 * 0.0) / 6 = 4.0; earnedCredits = 4.0, backlogCount = 1
        GpaSummary weighted = GradingCalculator.summarizeSubjects(List.of(sub1, sub2), customPolicy);
        assertThat(weighted.gpa()).isEqualByComparingTo("4.0");
        assertThat(weighted.totalCredits()).isEqualByComparingTo("6.0");
        assertThat(weighted.earnedCredits()).isEqualByComparingTo("4.0");
        assertThat(weighted.backlogCount()).isEqualTo(1);

        // Unweighted policy variant: (6.0 + 0.0) / 2 = 3.0
        GradingPolicySpec unweightedPolicy = new GradingPolicySpec(
                customPolicy.passMinimumPercentage(),
                false,
                2,
                PolicyRoundingMode.HALF_UP,
                customPolicy.bands());
        GpaSummary unweighted = GradingCalculator.summarizeSubjects(List.of(sub1, sub2), unweightedPolicy);
        assertThat(unweighted.gpa()).isEqualByComparingTo("3.00");
    }

    @Test
    void absentInExamCausesBacklogAndRoundingDownIsApplied() {
        GradingPolicySpec policy = new GradingPolicySpec(
                new BigDecimal("40.00"),
                true,
                2,
                PolicyRoundingMode.DOWN,
                List.of(
                        new GradeBandSpec("A", new BigDecimal("9.00"), new BigDecimal("70.00"), new BigDecimal("100.00"), true, 1),
                        new GradeBandSpec("B", new BigDecimal("7.00"), new BigDecimal("40.00"), new BigDecimal("69.99"), true, 2),
                        new GradeBandSpec("F", new BigDecimal("0.00"), new BigDecimal("0.00"), new BigDecimal("39.99"), false, 3)));

        // High internal (30/30) but absent in semester exam -> must fail and trigger F!
        SubjectOutcome absentOutcome = GradingCalculator.evaluateSubject(
                new BigDecimal("3.0"),
                List.of(
                        new ComponentScore(new BigDecimal("30"), new BigDecimal("30"), new BigDecimal("30"), false),
                        new ComponentScore(null, new BigDecimal("70"), new BigDecimal("70"), true)),
                policy);
        assertThat(absentOutcome.evaluated()).isTrue();
        assertThat(absentOutcome.passed()).isFalse();
        assertThat(absentOutcome.letterGrade()).isEqualTo("F");

        // Verify DOWN rounding: (3*9 + 2*7) / 5 = 41 / 5 = 8.20; add 1 credit of 7 -> 48 / 6 = 8.00;
        // or (2*9 + 1*7) / 3 = 25 / 3 = 8.3333 -> 8.33 with DOWN
        GpaSummary down = GradingCalculator.summarizeSubjects(
                List.of(
                        new SubjectOutcome(true, new BigDecimal("2.0"), new BigDecimal("80"), "A", new BigDecimal("9.00"), true),
                        new SubjectOutcome(true, new BigDecimal("1.0"), new BigDecimal("50"), "B", new BigDecimal("7.00"), true)),
                policy);
        assertThat(down.gpa()).isEqualByComparingTo("8.33");
    }
}
