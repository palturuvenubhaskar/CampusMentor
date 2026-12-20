package com.ccmms.institution;

import com.ccmms.audit.AuditService;
import com.ccmms.audit.AuditStates;
import com.ccmms.identity.AccessScopeService;
import com.ccmms.identity.ForeignKeyDeletionGuard;
import com.ccmms.institution.InstitutionDtos.BatchDto;
import com.ccmms.institution.InstitutionDtos.BatchRequest;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BatchService {

    private final BatchRepository batchRepository;
    private final AccessScopeService accessScopeService;
    private final AuditService auditService;
    private final ForeignKeyDeletionGuard deletionGuard;

    public BatchService(
            BatchRepository batchRepository,
            AccessScopeService accessScopeService,
            AuditService auditService,
            ForeignKeyDeletionGuard deletionGuard) {
        this.batchRepository = batchRepository;
        this.accessScopeService = accessScopeService;
        this.auditService = auditService;
        this.deletionGuard = deletionGuard;
    }

    @Transactional(readOnly = true)
    public List<BatchDto> listBatches() {
        accessScopeService.requireAdmin();
        return batchRepository.findAllByOrderByStartYearDesc().stream().map(BatchService::toDto).toList();
    }

    @Transactional
    public BatchDto createBatch(BatchRequest request) {
        accessScopeService.requireAdmin();
        validateYears(request);
        String name = request.name().trim();
        if (batchRepository.existsByNameIgnoreCase(name)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Batch name is already in use");
        }
        Batch batch = new Batch(name, request.startYear(), request.endYear());
        batchRepository.save(batch);
        auditService.record(
                "BATCH_CREATED", "BATCH", batch.getId().toString(),
                null, auditState(batch), "Batch created");
        return toDto(batch);
    }

    @Transactional
    public BatchDto updateBatch(UUID id, BatchRequest request) {
        accessScopeService.requireAdmin();
        Batch batch = findBatch(id);
        validateYears(request);
        String name = request.name().trim();
        if (!name.equalsIgnoreCase(batch.getName())
                && batchRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Batch name is already in use");
        }
        Map<String, Object> before = auditState(batch);
        batch.setName(name);
        batch.setStartYear(request.startYear());
        batch.setEndYear(request.endYear());
        batchRepository.save(batch);
        auditService.record(
                "BATCH_UPDATED", "BATCH", batch.getId().toString(),
                before, auditState(batch), "Batch updated");
        return toDto(batch);
    }

    @Transactional
    public BatchDto setBatchActive(UUID id, boolean active) {
        accessScopeService.requireAdmin();
        Batch batch = findBatch(id);
        Map<String, Object> before = Map.of("active", batch.isActive());
        batch.setActive(active);
        batchRepository.save(batch);
        auditService.record(
                active ? "BATCH_ACTIVATED" : "BATCH_DEACTIVATED",
                "BATCH", batch.getId().toString(),
                before, Map.of("active", active),
                active ? "Batch activated" : "Batch deactivated");
        return toDto(batch);
    }

    @Transactional
    public void deleteBatch(UUID id) {
        accessScopeService.requireAdmin();
        Batch batch = findBatch(id);
        deletionGuard.requireUnreferenced("public.batch", id, "batch");
        auditService.record(
                "BATCH_DELETED", "BATCH", id.toString(),
                auditState(batch), Map.of("deleted", true), "Batch permanently deleted by administrator");
        batchRepository.delete(batch);
    }

    private Batch findBatch(UUID id) {
        return batchRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));
    }

    private static void validateYears(BatchRequest request) {
        if (request.endYear() <= request.startYear()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "End year must be after start year");
        }
    }

    private static BatchDto toDto(Batch batch) {
        return new BatchDto(
                batch.getId(), batch.getName(), batch.getStartYear(), batch.getEndYear(),
                batch.isActive(), batch.getCreatedAt());
    }

    private static Map<String, Object> auditState(Batch batch) {
        return AuditStates.map(
                "name", batch.getName(),
                "startYear", batch.getStartYear(),
                "endYear", batch.getEndYear(),
                "active", batch.isActive());
    }
}
