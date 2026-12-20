package com.ccmms.leave;

import com.ccmms.files.PrivateFileService.StoredFileContent;
import com.ccmms.leave.LeaveDtos.AdjustLeaveDatesRequest;
import com.ccmms.leave.LeaveDtos.LeaveDecisionRequest;
import com.ccmms.leave.LeaveDtos.LeaveRejectRequest;
import com.ccmms.leave.LeaveDtos.LeaveRequestDto;
import com.ccmms.leave.LeaveDtos.ResolveConflictRequest;
import com.ccmms.leave.LeaveDtos.ReverseLeaveRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mentor/leave-requests")
public class MentorLeaveController {

    private final LeaveService leaveService;

    public MentorLeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping
    public List<LeaveRequestDto> list(
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(defaultValue = "false") boolean unresolvedConflictsOnly) {
        return leaveService.listMentorLeaveRequests(status, unresolvedConflictsOnly);
    }

    @PostMapping("/{id}/approve")
    public LeaveRequestDto approve(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) LeaveDecisionRequest request) {
        return leaveService.approveLeave(id, request == null ? null : request.remarks());
    }

    @PostMapping("/{id}/reject")
    public LeaveRequestDto reject(
            @PathVariable UUID id,
            @Valid @RequestBody LeaveRejectRequest request) {
        return leaveService.rejectLeave(id, request.remarks());
    }

    @PostMapping("/{id}/conflicts/{conflictId}/resolve")
    public LeaveRequestDto resolveConflict(
            @PathVariable UUID id,
            @PathVariable UUID conflictId,
            @Valid @RequestBody ResolveConflictRequest request) {
        return leaveService.resolveConflict(id, conflictId, request);
    }

    @PutMapping("/{id}/dates")
    public LeaveRequestDto adjustDates(
            @PathVariable UUID id,
            @Valid @RequestBody AdjustLeaveDatesRequest request) {
        return leaveService.adjustApprovedDates(id, request);
    }

    @PostMapping("/{id}/reverse")
    public LeaveRequestDto reverse(
            @PathVariable UUID id,
            @Valid @RequestBody ReverseLeaveRequest request) {
        return leaveService.reverseApprovedLeave(id, request.reason());
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable UUID id) {
        StoredFileContent file = leaveService.downloadMentorAttachment(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.bytes());
    }
}
