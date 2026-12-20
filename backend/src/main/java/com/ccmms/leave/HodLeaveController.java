package com.ccmms.leave;

import com.ccmms.files.PrivateFileService.StoredFileContent;
import com.ccmms.leave.LeaveDtos.LeaveRequestDto;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/hod/leave-requests")
public class HodLeaveController {

    private final LeaveService leaveService;

    public HodLeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @GetMapping
    public List<LeaveRequestDto> list(
            @RequestParam(required = false) UUID classSectionId,
            @RequestParam(required = false) LeaveStatus status) {
        return leaveService.listHodLeaveRequests(classSectionId, status);
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<byte[]> downloadAttachment(@PathVariable UUID id) {
        StoredFileContent file = leaveService.downloadHodAttachment(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.filename()).build().toString())
                .body(file.bytes());
    }
}
