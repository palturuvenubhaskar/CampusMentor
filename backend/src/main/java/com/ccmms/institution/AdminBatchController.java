package com.ccmms.institution;

import com.ccmms.institution.InstitutionDtos.BatchDto;
import com.ccmms.institution.InstitutionDtos.BatchRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/batches")
public class AdminBatchController {

    private final BatchService batchService;

    public AdminBatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @GetMapping
    public List<BatchDto> list() {
        return batchService.listBatches();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BatchDto create(@Valid @RequestBody BatchRequest request) {
        return batchService.createBatch(request);
    }

    @PatchMapping("/{id}")
    public BatchDto update(@PathVariable UUID id, @Valid @RequestBody BatchRequest request) {
        return batchService.updateBatch(id, request);
    }

    @PostMapping("/{id}/activate")
    public BatchDto activate(@PathVariable UUID id) {
        return batchService.setBatchActive(id, true);
    }

    @PostMapping("/{id}/deactivate")
    public BatchDto deactivate(@PathVariable UUID id) {
        return batchService.setBatchActive(id, false);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        batchService.deleteBatch(id);
    }
}
