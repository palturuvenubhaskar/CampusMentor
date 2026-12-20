package com.ccmms.mentoring;

import com.ccmms.mentoring.MentoringDtos.ActionItemInput;
import com.ccmms.mentoring.MentoringDtos.CreateMentoringSessionRequest;
import com.ccmms.mentoring.MentoringDtos.MentoringActionItemDto;
import com.ccmms.mentoring.MentoringDtos.MentoringSessionDto;
import com.ccmms.mentoring.MentoringDtos.UpdateActionItemStatusRequest;
import com.ccmms.mentoring.MentoringDtos.UpdateMentoringSessionRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mentor")
public class MentorMentoringController {

    private final MentoringService mentoringService;

    public MentorMentoringController(MentoringService mentoringService) {
        this.mentoringService = mentoringService;
    }

    @GetMapping("/mentoring")
    public List<MentoringSessionDto> listClassSessions() {
        return mentoringService.listMentorClassSessions();
    }

    @GetMapping("/students/{studentId}/mentoring")
    public List<MentoringSessionDto> listStudentSessions(@PathVariable UUID studentId) {
        return mentoringService.listMentorStudentSessions(studentId);
    }

    @PostMapping("/students/{studentId}/mentoring")
    public MentoringSessionDto createSession(
            @PathVariable UUID studentId,
            @Valid @RequestBody CreateMentoringSessionRequest request) {
        return mentoringService.createSession(studentId, request);
    }

    @PutMapping("/mentoring/{sessionId}")
    public MentoringSessionDto updateSession(
            @PathVariable UUID sessionId,
            @Valid @RequestBody UpdateMentoringSessionRequest request) {
        return mentoringService.updateSession(sessionId, request);
    }

    @PostMapping("/mentoring/{sessionId}/action-items")
    public MentoringSessionDto addActionItem(
            @PathVariable UUID sessionId,
            @Valid @RequestBody ActionItemInput request) {
        return mentoringService.addActionItem(sessionId, request);
    }

    @PatchMapping("/mentoring/action-items/{itemId}")
    public MentoringActionItemDto updateActionItemStatus(
            @PathVariable UUID itemId,
            @Valid @RequestBody UpdateActionItemStatusRequest request) {
        return mentoringService.updateActionItemStatus(itemId, request.status());
    }
}
