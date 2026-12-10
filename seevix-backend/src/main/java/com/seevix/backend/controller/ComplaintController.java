
package com.seevix.backend.controller;

import com.seevix.backend.dto.AIClassificationResponse;
import com.seevix.backend.entity.Complaint;
import com.seevix.backend.entity.User;
import com.seevix.backend.repository.ComplaintRepository;
import com.seevix.backend.repository.UserRepository;
import com.seevix.backend.service.AIAnalysisService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@RestController
@RequestMapping("/api/complaints")
@CrossOrigin(
    origins = {
        "http://localhost:5500",
        "http://127.0.0.1:5500"
    },
    allowCredentials = "true"
)
public class ComplaintController {

    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final AIAnalysisService aiAnalysisService;
    private final Path resolutionUploadPath;

    public ComplaintController(
            ComplaintRepository complaintRepository,
            UserRepository userRepository,
            AIAnalysisService aiAnalysisService,
            @Value("${seevix.upload.resolution-dir:uploads/resolutions}")
            String uploadDirectory) {

        this.complaintRepository = complaintRepository;
        this.userRepository = userRepository;
        this.aiAnalysisService = aiAnalysisService;

        this.resolutionUploadPath =
            Path.of(uploadDirectory).toAbsolutePath().normalize();
    }

    // =========================================
    // REQUEST RECORDS
    // =========================================

    public record RejectRequest(
        @NotBlank(message = "Rejection reason is required")
        @Size(max = 1000)
        String reason,

        @Size(max = 2000)
        String remarks
    ) {}

    public record ProgressRequest(
        @NotBlank(message = "Progress remarks are required")
        @Size(max = 2000)
        String remarks
    ) {}

    public record MonthlyComplaintCount(
        String month,
        long count
    ) {}

    public record CitizenDashboardResponse(
        long total,
        long pending,
        long underReview,
        long inProgress,
        long resolved,
        long rejected,
        List<MonthlyComplaintCount> monthlyComplaints,
        List<Complaint> complaints
    ) {}


    public record PublicComplaintTrackingResponse(
    Long id,
    String title,
    String category,
    String description,
    String address,
    String department,
    String priority,
    String status,
    String reviewDecision,
    String reviewedBy,
    LocalDateTime reviewedAt,
    LocalDateTime submittedAt,
    String progressRemarks,
    LocalDateTime progressUpdatedAt,
    String resolutionRemarks,
    LocalDateTime resolvedAt
) {}

    // =========================================
    // CREATE COMPLAINT WITH AI ANALYSIS
    // CITIZEN ONLY
    // =========================================

    @PostMapping
    public ResponseEntity<?> createComplaint(
            @RequestBody Complaint complaint,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        // Diagnostic role check: do not bypass authorization.
        if (user.getRole() == null ||
                !"CITIZEN".equalsIgnoreCase(user.getRole().name())) {

            System.out.println("========== COMPLAINT ACCESS DENIED ==========");
            System.out.println("User ID: " + user.getId());
            System.out.println("User email: " + user.getEmail());
            System.out.println("Database role: " + user.getRole());
            System.out.println("==============================================");

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of(
                    "success", false,
                    "message", "Only Citizen accounts can submit complaints.",
                    "actualRole", String.valueOf(user.getRole()),
                    "userEmail", user.getEmail() == null
                        ? "Unknown"
                        : user.getEmail()
                ));
        }

        if (complaint.getDescription() == null ||
                complaint.getDescription().isBlank()) {

            return ResponseEntity.badRequest()
                .body(Map.of("error", "Description is required"));
        }

        try {

            AIClassificationResponse response =
                aiAnalysisService.analyseComplaint(
                    complaint.getDescription()
                );

            if (response == null ||
                    !response.success() ||
                    response.analysis() == null) {

                return ResponseEntity.internalServerError()
                    .body(Map.of(
                        "error",
                        "AI analysis returned an invalid response"
                    ));
            }

            AIClassificationResponse.Analysis analysis =
                response.analysis();

            complaint.setCategory(analysis.category());
            complaint.setPriority(analysis.suggested_priority());
            complaint.setDepartment(analysis.department());

            // Link complaint to the authenticated Citizen.
            complaint.setCitizen(user);

            String trackingCode = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .toUpperCase();

            complaint.setTrackingCode(trackingCode);

            Complaint savedComplaint =
                complaintRepository.save(complaint);

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Complaint submitted successfully",
                "complaintId", savedComplaint.getId(),
                "trackingCode", savedComplaint.getTrackingCode()
            ));

        } catch (Exception error) {

            error.printStackTrace();

            return ResponseEntity.internalServerError()
                .body(Map.of(
                    "error",
                    "Complaint could not be analysed or saved",
                    "message",
                    "Please check that the AI server and database are running."
                ));
        }
    }

    // =========================================
   // CITIZEN PERSONAL DASHBOARD
@GetMapping("/my")
public ResponseEntity<?> getMyComplaints(
        Authentication authentication) { System.out.println("========== MAP API DEBUG ==========");
System.out.println("Authentication: " + authentication);
System.out.println("Principal: " +
    (authentication == null ? "NULL" : authentication.getPrincipal()));
System.out.println("Authorities: " +
    (authentication == null ? "NULL" : authentication.getAuthorities()));
System.out.println("===================================");

    User user = getLoggedInUser(authentication);

    if (user == null) {
        return unauthorized();
    }

    // Get only complaints belonging to this logged-in user.
    List<Complaint> complaints =
        complaintRepository.findByCitizen_IdOrderBySubmittedAtDesc(
            user.getId()
        );

    long total = complaints.size();
    long pending = countStatus(complaints, "Submitted");
    long underReview = countStatus(complaints, "Under Review");
    long inProgress = countStatus(complaints, "In Progress");
    long resolved = countStatus(complaints, "Resolved");
    long rejected = countStatus(complaints, "Rejected");

    Map<YearMonth, Long> monthlyCounts = new TreeMap<>();

    for (Complaint complaint : complaints) {
        if (complaint.getSubmittedAt() != null) {
            YearMonth month =
                YearMonth.from(complaint.getSubmittedAt());

            monthlyCounts.merge(month, 1L, Long::sum);
        }
    }

    DateTimeFormatter formatter =
        DateTimeFormatter.ofPattern("MMM yyyy");

    List<MonthlyComplaintCount> monthlyComplaints =
        monthlyCounts.entrySet()
            .stream()
            .map(entry -> new MonthlyComplaintCount(
                entry.getKey().format(formatter),
                entry.getValue()
            ))
            .toList();

    CitizenDashboardResponse dashboard =
        new CitizenDashboardResponse(
            total,
            pending,
            underReview,
            inProgress,
            resolved,
            rejected,
            monthlyComplaints,
            complaints
        );

    return ResponseEntity.ok(dashboard);
}


// =========================================
// PUBLIC ISSUES MAP
// Shows complaint locations without personal data
// =========================================

public record PublicMapComplaint(
    Long id,
    String title,
    String category,
    String address,
    String department,
    String status,
    Double latitude,
    Double longitude
) {}

@GetMapping("/public-map")
public ResponseEntity<?> getPublicMapComplaints() {

    List<PublicMapComplaint> complaints =
        complaintRepository.findAll()
            .stream()
            .filter(c -> c.getLatitude() != null &&
                         c.getLongitude() != null)
            .map(c -> new PublicMapComplaint(
                c.getId(),
                c.getTitle(),
                c.getCategory(),
                c.getAddress(),
                c.getDepartment(),
                c.getStatus(),
                c.getLatitude(),
                c.getLongitude()
            ))
            .toList();

    return ResponseEntity.ok(complaints);
}


    // =========================================
    // GET ALL COMPLAINTS
    // ADMIN: ALL
    // AUTHORITY: OWN DEPARTMENT
    // =========================================

    @GetMapping
    public ResponseEntity<?> getAllComplaints(
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (user.getRole() == User.Role.ADMIN) {
            return ResponseEntity.ok(
                complaintRepository.findAll()
            );
        }

        if (user.getRole() == User.Role.AUTHORITY) {

            if (user.getDepartment() == null ||
                    user.getDepartment().isBlank()) {

                return ResponseEntity.ok(List.of());
            }

            return ResponseEntity.ok(
                complaintRepository
                    .findByDepartmentIgnoreCaseOrderBySubmittedAtDesc(
                        user.getDepartment()
                    )
            );
        }

        return forbidden();
    }

    // =========================================
    // AUTHORITY DASHBOARD STATISTICS
    // =========================================

    @GetMapping("/authority/stats")
    public ResponseEntity<?> getAuthorityStats(
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        if (user.getRole() == User.Role.ADMIN) {

            List<Complaint> all =
                complaintRepository.findAll();

            return ResponseEntity.ok(Map.of(
                "total", all.size(),
                "pending", countStatus(all, "Submitted"),
                "underReview", countStatus(all, "Under Review"),
                "inProgress", countStatus(all, "In Progress"),
                "resolved", countStatus(all, "Resolved"),
                "rejected", countStatus(all, "Rejected")
            ));
        }

        String department = user.getDepartment();

        if (department == null || department.isBlank()) {

            return ResponseEntity.ok(Map.of(
                "total", 0,
                "pending", 0,
                "underReview", 0,
                "inProgress", 0,
                "resolved", 0,
                "rejected", 0
            ));
        }

        List<Complaint> departmentComplaints =
            complaintRepository
                .findByDepartmentIgnoreCaseOrderBySubmittedAtDesc(
                    department
                );

        return ResponseEntity.ok(Map.of(
            "total",
            complaintRepository.countByDepartmentIgnoreCase(
                department
            ),

            "pending",
            complaintRepository
                .countByDepartmentIgnoreCaseAndStatusIgnoreCase(
                    department, "Submitted"
                ),

            "underReview",
            complaintRepository
                .countByDepartmentIgnoreCaseAndStatusIgnoreCase(
                    department, "Under Review"
                ),

            "inProgress",
            complaintRepository
                .countByDepartmentIgnoreCaseAndStatusIgnoreCase(
                    department, "In Progress"
                ),

            "resolved",
            complaintRepository
                .countByDepartmentIgnoreCaseAndStatusIgnoreCase(
                    department, "Resolved"
                ),

            "rejected",
            countStatus(departmentComplaints, "Rejected")
        ));
    }

    // =========================================
    // PUBLIC TRACKING BY NUMERIC COMPLAINT ID
    // Login is not required for this endpoint.
    // =========================================

    @GetMapping("/public-track/{id}")
    public ResponseEntity<?> publicTrackComplaint(
            @PathVariable Long id) {

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                    "success", false,
                    "message", "Complaint ID not found."
                ));
        }

        PublicComplaintTrackingResponse response =
            new PublicComplaintTrackingResponse(
                complaint.getId(),
                complaint.getTitle(),
                complaint.getCategory(),
                complaint.getDescription(),
                complaint.getAddress(),
                complaint.getDepartment(),
                complaint.getPriority(),
                complaint.getStatus(),
                complaint.getReviewDecision(),
                complaint.getReviewedBy(),
                complaint.getReviewedAt(),
                complaint.getSubmittedAt(),
                complaint.getProgressRemarks(),
                complaint.getProgressUpdatedAt(),
                complaint.getResolutionRemarks(),
                complaint.getResolvedAt()
            );

        return ResponseEntity.ok(response);
    }

    // =========================================
    // GET SINGLE COMPLAINT
    // =========================================

    @GetMapping("/{id}")
    public ResponseEntity<?> getComplaintById(
            @PathVariable Long id,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        return ResponseEntity.ok(complaint);
    }

    // =========================================
    // ACCEPT COMPLAINT
    // =========================================

    @PostMapping("/{id}/accept")
    public ResponseEntity<?> acceptComplaint(
            @PathVariable Long id,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        if ("REJECTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Rejected complaints cannot be accepted."
                ));
        }

        if ("ACCEPTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Complaint has already been accepted."
                ));
        }

        complaint.setReviewDecision("ACCEPTED");
        complaint.setStatus("Under Review");
        complaint.setReviewedBy(user.getFullName());
        complaint.setReviewedAt(LocalDateTime.now());
        complaint.setRejectionReason(null);

        Complaint saved =
            complaintRepository.save(complaint);

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Complaint accepted successfully",
            "complaintId", saved.getId(),
            "reviewDecision", saved.getReviewDecision(),
            "status", saved.getStatus(),
            "reviewedBy", saved.getReviewedBy()
        ));
    }

    // =========================================
    // REJECT COMPLAINT
    // =========================================

    @PostMapping("/{id}/reject")
    public ResponseEntity<?> rejectComplaint(
            @PathVariable Long id,
            @Valid @RequestBody RejectRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        if ("ACCEPTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Accepted complaints cannot be rejected."
                ));
        }

        complaint.setReviewDecision("REJECTED");
        complaint.setStatus("Rejected");

        complaint.setRejectionReason(
            request.reason().trim()
        );

        complaint.setOfficerRemarks(
            request.remarks() == null
                ? null
                : request.remarks().trim()
        );

        complaint.setReviewedBy(user.getFullName());
        complaint.setReviewedAt(LocalDateTime.now());

        Complaint saved =
            complaintRepository.save(complaint);

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Complaint rejected successfully",
            "complaintId", saved.getId(),
            "reviewDecision", saved.getReviewDecision(),
            "status", saved.getStatus(),
            "rejectionReason", saved.getRejectionReason(),
            "reviewedBy", saved.getReviewedBy()
        ));
    }

    // =========================================
    // UPDATE WORK PROGRESS
    // =========================================

    @PatchMapping("/{id}/progress")
    public ResponseEntity<?> updateProgress(
            @PathVariable Long id,
            @Valid @RequestBody ProgressRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        if (!"ACCEPTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Accept the complaint before updating its progress."
                ));
        }

        if ("Resolved".equalsIgnoreCase(complaint.getStatus()) ||
                "Rejected".equalsIgnoreCase(complaint.getStatus())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "This complaint is already closed."
                ));
        }

        complaint.setProgressRemarks(request.remarks().trim());
        complaint.setProgressUpdatedAt(LocalDateTime.now());
        complaint.setStatus("In Progress");

        Complaint saved =
            complaintRepository.save(complaint);

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Progress updated successfully",
            "complaintId", saved.getId(),
            "status", saved.getStatus(),
            "progressRemarks", saved.getProgressRemarks(),
            "progressUpdatedAt", saved.getProgressUpdatedAt()
        ));
    }

    // =========================================
    // SUBMIT RESOLUTION
    // =========================================

    @PostMapping(
        value = "/{id}/resolve",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<?> resolveComplaint(
            @PathVariable Long id,
            @RequestParam("remarks") String remarks,
            @RequestParam("image") MultipartFile image,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        if (!"ACCEPTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Only accepted complaints can be resolved."
                ));
        }

        if (!"In Progress".equalsIgnoreCase(complaint.getStatus())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Update complaint progress before submitting resolution."
                ));
        }

        if (remarks == null || remarks.isBlank()) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Resolution remarks are required."
                ));
        }

        if (remarks.trim().length() > 2000) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Resolution remarks cannot exceed 2000 characters."
                ));
        }

        if (image == null || image.isEmpty()) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "After-repair evidence photograph is required."
                ));
        }

        if (image.getSize() > 10 * 1024 * 1024) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Image size must not exceed 10 MB."
                ));
        }

        String extension =
            getAllowedImageExtension(image.getContentType());

        if (extension == null) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "success", false,
                    "message", "Only JPEG, PNG and WebP images are allowed."
                ));
        }

        String storedFileName =
            UUID.randomUUID() + extension;

        Path destination =
            resolutionUploadPath.resolve(storedFileName).normalize();

        if (!destination.startsWith(resolutionUploadPath)) {
            return ResponseEntity.badRequest().build();
        }

        try {

            Files.createDirectories(resolutionUploadPath);

            Files.copy(
                image.getInputStream(),
                destination,
                StandardCopyOption.REPLACE_EXISTING
            );

            complaint.setResolutionRemarks(remarks.trim());
            complaint.setResolutionImageName(storedFileName);
            complaint.setResolvedBy(user.getFullName());
            complaint.setResolvedAt(LocalDateTime.now());
            complaint.setStatus("Resolved");

            Complaint saved =
                complaintRepository.save(complaint);

            return ResponseEntity.ok(Map.of(
                "success", true,
                "message", "Complaint resolved successfully",
                "complaintId", saved.getId(),
                "status", saved.getStatus(),
                "resolutionRemarks", saved.getResolutionRemarks(),
                "resolutionImage",
                "/api/complaints/" + saved.getId() + "/resolution-image",
                "resolvedBy", saved.getResolvedBy(),
                "resolvedAt", saved.getResolvedAt()
            ));

        } catch (Exception error) {

            error.printStackTrace();

            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                // Preserve original failure.
            }

            return ResponseEntity.internalServerError()
                .body(Map.of(
                    "success", false,
                    "message", "Could not save complaint resolution."
                ));
        }
    }

    // =========================================
    // GET RESOLUTION PHOTOGRAPH
    // =========================================

    @GetMapping("/{id}/resolution-image")
    public ResponseEntity<?> getResolutionImage(
            @PathVariable Long id,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        String imageName = complaint.getResolutionImageName();

        if (imageName == null || imageName.isBlank()) {
            return ResponseEntity.notFound().build();
        }

        try {

            Path imagePath =
                resolutionUploadPath.resolve(imageName).normalize();

            if (!imagePath.startsWith(resolutionUploadPath) ||
                    !Files.isRegularFile(imagePath)) {

                return ResponseEntity.notFound().build();
            }

            Resource resource =
                new UrlResource(imagePath.toUri());

            MediaType contentType =
                getImageMediaType(imageName);

            return ResponseEntity.ok()
                .contentType(contentType)
                .header(
                    HttpHeaders.CONTENT_DISPOSITION,
                    ContentDisposition.inline()
                        .filename(
                            "resolution-evidence" +
                            getExtension(imageName)
                        )
                        .build()
                        .toString()
                )
                .body(resource);

        } catch (Exception error) {

            return ResponseEntity.internalServerError()
                .body(Map.of(
                    "error",
                    "Could not retrieve resolution photograph."
                ));
        }
    }

    // =========================================
    // UPDATE COMPLAINT STATUS
    // =========================================

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> updateComplaintStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication);

        if (user == null) {
            return unauthorized();
        }

        if (!isAuthorityOrAdmin(user)) {
            return forbidden();
        }

        String newStatus = request.get("status");

        List<String> allowedStatuses = List.of(
            "Submitted",
            "Under Review",
            "In Progress"
        );

        if (newStatus == null ||
                !allowedStatuses.contains(newStatus)) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Invalid status. Use the resolution endpoint to mark a complaint resolved."
                ));
        }

        Complaint complaint =
            complaintRepository.findById(id).orElse(null);

        if (complaint == null) {
            return ResponseEntity.notFound().build();
        }

        if (!canAccessComplaint(user, complaint)) {
            return forbidden();
        }

        if ("REJECTED".equalsIgnoreCase(
                complaint.getReviewDecision())) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Rejected complaints cannot be reopened through this endpoint."
                ));
        }

        if ("ACCEPTED".equalsIgnoreCase(
                complaint.getReviewDecision()) == false &&
                "In Progress".equals(newStatus)) {

            return ResponseEntity.badRequest()
                .body(Map.of(
                    "error",
                    "Accept the complaint before starting work."
                ));
        }

        complaint.setStatus(newStatus);

        Complaint updated =
            complaintRepository.save(complaint);

        return ResponseEntity.ok(updated);
    }

    // =========================================
    // HELPER METHODS
    // =========================================

    private String getAllowedImageExtension(String contentType) {

        if (contentType == null) {
            return null;
        }

        return switch (contentType.toLowerCase()) {
            case "image/jpeg", "image/jpg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> null;
        };
    }

    private String getExtension(String fileName) {

        int dot = fileName.lastIndexOf('.');

        if (dot < 0) {
            return "";
        }

        return fileName.substring(dot).toLowerCase();
    }

    private MediaType getImageMediaType(String fileName) {

        return switch (getExtension(fileName)) {
            case ".jpg", ".jpeg" -> MediaType.IMAGE_JPEG;
            case ".png" -> MediaType.IMAGE_PNG;
            case ".webp" -> MediaType.parseMediaType("image/webp");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    private User getLoggedInUser(
            Authentication authentication) {

        if (authentication == null ||
                authentication.getPrincipal() == null) {

            return null;
        }

        Object principal = authentication.getPrincipal();

        if (!(principal instanceof Long userId)) {
            return null;
        }

        return userRepository.findById(userId).orElse(null);
    }

    private boolean isAuthorityOrAdmin(User user) {

        return user.getRole() == User.Role.AUTHORITY ||
            user.getRole() == User.Role.ADMIN;
    }

    private boolean canAccessComplaint(
            User user,
            Complaint complaint) {

        if (user.getRole() == User.Role.ADMIN) {
            return true;
        }

        if (user.getRole() == User.Role.CITIZEN) {

            return complaint.getCitizen() != null &&
                complaint.getCitizen().getId().equals(user.getId());
        }

        if (user.getRole() == User.Role.AUTHORITY) {

            return user.getDepartment() != null &&
                complaint.getDepartment() != null &&
                user.getDepartment().equalsIgnoreCase(
                    complaint.getDepartment()
                );
        }

        return false;
    }

    private long countStatus(
            List<Complaint> complaints,
            String status) {

        return complaints.stream()
            .filter(c -> c.getStatus() != null)
            .filter(c -> c.getStatus().equalsIgnoreCase(status))
            .count();
    }

    private ResponseEntity<?> unauthorized() {

        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
            .body(Map.of(
                "success", false,
                "message", "Authentication required"
            ));
    }

    private ResponseEntity<?> forbidden() {

        return ResponseEntity.status(HttpStatus.FORBIDDEN)
            .body(Map.of(
                "success", false,
                "message", "You are not authorised to access this complaint"
            ));
    }
}
