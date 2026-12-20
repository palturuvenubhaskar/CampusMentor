package com.ccmms.leave;

import com.ccmms.files.PrivateFileService.StoredFileContent;
import com.ccmms.leave.LeaveDtos.CancelLeaveRequest;
import com.ccmms.leave.LeaveDtos.LeaveRequestDto;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/student/me/leave-requests")
public class StudentLeaveController {

    private final LeaveService leaveService;

    public StudentLeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping
    public List<LeaveRequestDto> listMine() {
        return leaveService.listStudentLeaveRequests();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public LeaveRequestDto submit(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String reason,
            @RequestParam(required = false) MultipartFile attachment) {
        return leaveService.submitStudentLeave(startDate, endDate, reason, attachment);
    }

    @PostMapping("/{id}/cancel")
    public LeaveRequestDto cancelPending(
            @PathVariable UUID id,
            @RequestBody(required = false) CancelLeaveRequest request) {
        return leaveService.cancelStudentPendingLeave(id, request == null ? null : request.reason());
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable UUID id) {
        StoredFileContent file = leaveService.downloadStudentAttachment(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.bytes());
    }
}
