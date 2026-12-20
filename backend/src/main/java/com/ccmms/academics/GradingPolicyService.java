package com.ccmms.academics;

import com.ccmms.academics.AcademicsDtos.GradeBandDto;
import com.ccmms.academics.AcademicsDtos.GradeBandInput;
import com.ccmms.academics.AcademicsDtos.GradingPolicyDto;
import com.ccmms.academics.AcademicsDtos.UpdateGradingPolicyRequest;
import com.ccmms.academics.GradingCalculator.GradeBandSpec;
import com.ccmms.academics.GradingCalculator.GradingPolicySpec;
import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.AppUser;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class GradingPolicyService {

    private final GradingPolicyRepository policyRepository;
    private final GradeBandRepository bandRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;

    public GradingPolicyService(
            GradingPolicyRepository policyRepository,
            GradeBandRepository bandRepository,
            AccessScopeService accessScopeService,
            AuditService auditService) {
        this.policyRepository = policyRepository;
        this.bandRepository = bandRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public GradingPolicyDto getPolicy() {
        accessScopeService.currentUser();
        GradingPolicy policy = requirePolicy();
        List<GradeBand> bands = bandRepository.findByPolicyIdOrderBySortOrderAsc(policy.getId());
        return toDto(policy, bands);
    }

    @Transactional(readOnly = true)
    public GradingPolicySpec loadPolicySpec() {
        GradingPolicy policy = requirePolicy();
        List<GradeBandSpec> bands = bandRepository.findByPolicyIdOrderBySortOrderAsc(policy.getId())
                .stream()
                .map(b -> new GradeBandSpec(
                        b.getLetterGrade(),
                        b.getGradePoint(),
                        b.getMinPercentage(),
                        b.getMaxPercentage(),
                        b.isPassing(),
                        b.getSortOrder()))
                .toList();
        return new GradingPolicySpec(
                policy.getPassMinimumPercentage(),
                policy.isCreditWeighted(),
                policy.getRoundingScale(),
                policy.getRoundingMode(),
                bands);
    }

    @Transactional
    public GradingPolicyDto updatePolicy(UpdateGradingPolicyRequest request) {
        AppUser admin = accessScopeService.requireAdmin();
        GradingPolicy policy = requirePolicy();

        validateBands(request.bands());
        var before = AuditStates.map(
                "passMinimumPercentage", policy.getPassMinimumPercentage(),
                "creditWeighted", policy.isCreditWeighted(),
                "roundingScale", policy.getRoundingScale(),
                "roundingMode", policy.getRoundingMode().name());

        policy.updateRules(
                request.passMinimumPercentage(),
                request.creditWeighted(),
                request.roundingScale(),
                request.roundingMode(),
                admin.getId());
        policyRepository.save(policy);

        bandRepository.deleteByPolicyId(policy.getId());
        bandRepository.flush();

        int order = 1;
        for (GradeBandInput input : request.bands()) {
            bandRepository.save(new GradeBand(
                    policy.getId(),
                    input.letterGrade().trim().toUpperCase(Locale.ROOT),
                    input.gradePoint(),
                    input.minPercentage(),
                    input.maxPercentage(),
                    input.passing(),
                    order++));
        }

        List<GradeBand> savedBands = bandRepository.findByPolicyIdOrderBySortOrderAsc(policy.getId());
        auditService.record(
                "GRADING_POLICY_UPDATED",
                "GRADING_POLICY",
                policy.getId().toString(),
                before,
                AuditStates.map(
                        "passMinimumPercentage", policy.getPassMinimumPercentage(),
                        "creditWeighted", policy.isCreditWeighted(),
                        "roundingScale", policy.getRoundingScale(),
                        "roundingMode", policy.getRoundingMode().name(),
                        "bandCount", savedBands.size()),
                "Updated grading scale and calculation rules");

        return toDto(policy, savedBands);
    }

    private GradingPolicy requirePolicy() {
        return policyRepository.findById(GradingPolicy.DEFAULT_POLICY_ID)
                .orElseThrow(() -> new IllegalStateException("Default grading policy row is missing"));
    }

    private static void validateBands(List<GradeBandInput> bands) {
        Set<String> seenLetters = new HashSet<>();
        boolean hasPassing = false;
        boolean hasFailing = false;
        for (GradeBandInput band : bands) {
            String letter = band.letterGrade().trim().toUpperCase(Locale.ROOT);
            if (!seenLetters.add(letter)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Duplicate grade letter: " + letter);
            }
            if (band.minPercentage().compareTo(band.maxPercentage()) > 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Grade band " + letter + " minPercentage exceeds maxPercentage");
            }
            if (band.passing()) {
                hasPassing = true;
            } else {
                hasFailing = true;
            }
        }
        if (!hasPassing || !hasFailing) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Grading scale must include at least one passing band and one failing band");
        }
        List<GradeBandInput> sorted = bands.stream()
                .sorted((a, b) -> a.minPercentage().compareTo(b.minPercentage()))
                .toList();
        for (int i = 1; i < sorted.size(); i++) {
            BigDecimal prevMax = sorted.get(i - 1).maxPercentage();
            BigDecimal currMin = sorted.get(i).minPercentage();
            if (currMin.compareTo(prevMax) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Grade band percentage ranges must not overlap (" + sorted.get(i - 1).letterGrade()
                                + " and " + sorted.get(i).letterGrade() + ")");
            }
        }
    }

    private static GradingPolicyDto toDto(GradingPolicy policy, List<GradeBand> bands) {
        List<GradeBandDto> bandDtos = bands.stream()
                .map(b -> new GradeBandDto(
                        b.getId(),
                        b.getLetterGrade(),
                        b.getGradePoint(),
                        b.getMinPercentage(),
                        b.getMaxPercentage(),
                        b.isPassing(),
                        b.getSortOrder()))
                .toList();
        return new GradingPolicyDto(
                policy.getId(),
                policy.getPassMinimumPercentage(),
                policy.isCreditWeighted(),
                policy.getRoundingScale(),
                policy.getRoundingMode(),
                policy.getUpdatedAt(),
                bandDtos);
    }
}
