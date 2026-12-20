package com.ccmms.mentoring;

import com.ccmms.mentoring.MentoringDtos.StudentMentoringSessionDto;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/me/mentoring")
public class StudentMentoringController {

    private final MentoringService mentoringService;

    public StudentMentoringController(MentoringService mentoringService) {
        this.mentoringService = mentoringService;
    }

    @GetMapping
    public List<StudentMentoringSessionDto> myMentoring() {
        return mentoringService.listStudentSelfMentoring();
    }
}
