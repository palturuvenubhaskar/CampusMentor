package com.ccmms.identity;

import com.ccmms.identity.IdentityDtos.SessionUserDto;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    private final AccessScopeService accessScopeService;

    public StudentController(AccessScopeService accessScopeService) {
        this.accessScopeService = accessScopeService;
    }

    @GetMapping("/me")
    public SessionUserDto me() {
        AppUser student = accessScopeService.requireStudent();
        return accessScopeService.toSessionUser(student);
    }
}
