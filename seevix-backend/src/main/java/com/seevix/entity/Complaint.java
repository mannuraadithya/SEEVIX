
package com.seevix.backend.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

@Entity
@Table(name = "complaints")
public class Complaint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // =====================================
    // PUBLIC TRACKING CODE
    // =====================================

    @Column(name = "tracking_code", length = 32, unique = true, nullable = false)
    private String trackingCode;

    // =====================================
    // CITIZEN WHO SUBMITTED THE COMPLAINT
    // =====================================

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "citizen_id")
    private User citizen;

    // =====================================
    // CITIZEN COMPLAINT INFORMATION
    // =====================================

    @NotBlank(message = "Complaint title is required")
    @Size(max = 255)
    @Column(nullable = false)
    private String title;

    @Column(length = 100)
    private String category;

    @NotBlank(message = "Complaint description is required")
    @Size(max = 2000)
    @Column(length = 2000)
    private String description;

    @Column(length = 500)
    private String address;

    private Double latitude;

    private Double longitude;

    // =====================================
    // AI ANALYSIS INFORMATION
    // =====================================

    @Column(length = 50)
    private String priority;

    @Column(length = 150)
    private String department;

    // =====================================
    // COMPLAINT WORKFLOW
    // =====================================

    @Column(length = 50)
    private String status = "Submitted";

    @Column(length = 30)
    private String reviewDecision = "PENDING";

    // =====================================
    // GOVERNMENT OFFICER REVIEW
    // =====================================

    @Column(length = 1000)
    private String rejectionReason;

    @Column(length = 2000)
    private String officerRemarks;

    @Column(length = 150)
    private String reviewedBy;

    private LocalDateTime reviewedAt;

    // =====================================
    // ORIGINAL COMPLAINT IMAGE
    // =====================================

    @Column(length = 255)
    private String imageName;

    // =====================================
    // WORK PROGRESS INFORMATION
    // =====================================

    @Column(length = 2000)
    private String progressRemarks;

    private LocalDateTime progressUpdatedAt;

    // =====================================
    // RESOLUTION INFORMATION
    // =====================================

    @Column(length = 2000)
    private String resolutionRemarks;

    @Column(length = 255)
    private String resolutionImageName;

    @Column(length = 150)
    private String resolvedBy;

    private LocalDateTime resolvedAt;

    // =====================================
    // DATE INFORMATION
    // =====================================

    private LocalDateTime submittedAt;

    @PrePersist
    protected void onCreate() {

        if (submittedAt == null) {
            submittedAt = LocalDateTime.now();
        }

        if (status == null || status.isBlank()) {
            status = "Submitted";
        }

        if (reviewDecision == null || reviewDecision.isBlank()) {
            reviewDecision = "PENDING";
        }
    }

    // =====================================
    // CITIZEN GETTER AND SETTER
    // =====================================

    public User getCitizen() {
        return citizen;
    }

    public void setCitizen(User citizen) {
        this.citizen = citizen;
    }

    // =====================================
    // TRACKING CODE GETTER AND SETTER
    // =====================================

    public String getTrackingCode() {
        return trackingCode;
    }

    public void setTrackingCode(String trackingCode) {
        this.trackingCode = trackingCode;
    }

    // =====================================
    // GETTERS AND SETTERS
    // =====================================

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public Double getLatitude() {
        return latitude;
    }

    public void setLatitude(Double latitude) {
        this.latitude = latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public String getPriority() {
        return priority;
    }

    public void setPriority(String priority) {
        this.priority = priority;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getReviewDecision() {
        return reviewDecision;
    }

    public void setReviewDecision(String reviewDecision) {
        this.reviewDecision = reviewDecision;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public String getOfficerRemarks() {
        return officerRemarks;
    }

    public void setOfficerRemarks(String officerRemarks) {
        this.officerRemarks = officerRemarks;
    }

    public String getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(String reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public String getImageName() {
        return imageName;
    }

    public void setImageName(String imageName) {
        this.imageName = imageName;
    }

    public String getProgressRemarks() {
        return progressRemarks;
    }

    public void setProgressRemarks(String progressRemarks) {
        this.progressRemarks = progressRemarks;
    }

    public LocalDateTime getProgressUpdatedAt() {
        return progressUpdatedAt;
    }

    public void setProgressUpdatedAt(LocalDateTime progressUpdatedAt) {
        this.progressUpdatedAt = progressUpdatedAt;
    }

    public String getResolutionRemarks() {
        return resolutionRemarks;
    }

    public void setResolutionRemarks(String resolutionRemarks) {
        this.resolutionRemarks = resolutionRemarks;
    }

    public String getResolutionImageName() {
        return resolutionImageName;
    }

    public void setResolutionImageName(String resolutionImageName) {
        this.resolutionImageName = resolutionImageName;
    }

    public String getResolvedBy() {
        return resolvedBy;
    }

    public void setResolvedBy(String resolvedBy) {
        this.resolvedBy = resolvedBy;
    }

    public LocalDateTime getResolvedAt() {
        return resolvedAt;
    }

    public void setResolvedAt(LocalDateTime resolvedAt) {
        this.resolvedAt = resolvedAt;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }
}
