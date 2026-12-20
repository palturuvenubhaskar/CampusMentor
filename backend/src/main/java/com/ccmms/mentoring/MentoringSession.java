package com.ccmms.mentoring;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "mentoring_session")
public class MentoringSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "student_id", nullable = false)
    private UUID studentId;

    @Column(name = "class_section_id", nullable = false)
    private UUID classSectionId;

    @Column(name = "mentor_user_id", nullable = false)
    private UUID mentorUserId;

    @Column(name = "mentor_username", nullable = false, length = 60)
    private String mentorUsername;

    @Column(name = "session_date", nullable = false)
    private LocalDate sessionDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "meeting_type", nullable = false, length = 30)
    private MeetingType meetingType;

    @Column(name = "discussion_summary", nullable = false, length = 2000)
    private String discussionSummary;

    @Column(name = "internal_notes", length = 2000)
    private String internalNotes;

    @Column(name = "student_action_plan", length = 2000)
    private String studentActionPlan;

    @Column(name = "share_with_student", nullable = false)
    private boolean shareWithStudent = true;

    @Column(name = "follow_up_date")
    private LocalDate followUpDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MentoringStatus status = MentoringStatus.OPEN;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected MentoringSession() {
    }

    public MentoringSession(
            UUID studentId,
            UUID classSectionId,
            UUID mentorUserId,
            String mentorUsername,
            LocalDate sessionDate,
            MeetingType meetingType,
            String discussionSummary,
            String internalNotes,
            String studentActionPlan,
            boolean shareWithStudent,
            LocalDate followUpDate,
            MentoringStatus status) {
        this.studentId = studentId;
        this.classSectionId = classSectionId;
        this.mentorUserId = mentorUserId;
        this.mentorUsername = mentorUsername;
        this.sessionDate = sessionDate;
        this.meetingType = meetingType;
        this.discussionSummary = discussionSummary;
        this.internalNotes = internalNotes;
        this.studentActionPlan = studentActionPlan;
        this.shareWithStudent = shareWithStudent;
        this.followUpDate = followUpDate;
        this.status = status;
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(
            LocalDate sessionDate,
            MeetingType meetingType,
            String discussionSummary,
            String internalNotes,
            String studentActionPlan,
            boolean shareWithStudent,
            LocalDate followUpDate,
            MentoringStatus status) {
        this.sessionDate = sessionDate;
        this.meetingType = meetingType;
        this.discussionSummary = discussionSummary;
        this.internalNotes = internalNotes;
        this.studentActionPlan = studentActionPlan;
        this.shareWithStudent = shareWithStudent;
        this.followUpDate = followUpDate;
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getStudentId() {
        return studentId;
    }

    public UUID getClassSectionId() {
        return classSectionId;
    }

    public UUID getMentorUserId() {
        return mentorUserId;
    }

    public String getMentorUsername() {
        return mentorUsername;
    }

    public LocalDate getSessionDate() {
        return sessionDate;
    }

    public MeetingType getMeetingType() {
        return meetingType;
    }

    public String getDiscussionSummary() {
        return discussionSummary;
    }

    public String getInternalNotes() {
        return internalNotes;
    }

    public String getStudentActionPlan() {
        return studentActionPlan;
    }

    public boolean isShareWithStudent() {
        return shareWithStudent;
    }

    public LocalDate getFollowUpDate() {
        return followUpDate;
    }

    public MentoringStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
