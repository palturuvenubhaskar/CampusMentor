package com.ccmms.classmanagement;

import com.ccmms.classmanagement.ClassManagementDtos.ClassSectionDto;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mentor")
public class MentorController {

    private final ClassSectionService classSectionService;

    public MentorController(ClassSectionService classSectionService) {
        this.classSectionService = classSectionService;
    }

    @GetMapping("/class")
    public ClassSectionDto myClass() {
        return classSectionService.getMyClass();
    }

    @GetMapping("/classes/{classSectionId}")
    public ClassSectionDto classById(@PathVariable UUID classSectionId) {
        return classSectionService.getClassForMentor(classSectionId);
    }
}
