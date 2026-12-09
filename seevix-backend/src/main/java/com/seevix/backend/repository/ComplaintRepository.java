
package com.seevix.backend.repository;

import com.seevix.backend.entity.Complaint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ComplaintRepository
        extends JpaRepository<Complaint, Long> {

    // Citizen dashboard
    List<Complaint> findByCitizen_IdOrderBySubmittedAtDesc(
        Long citizenId
    );

    // Authority department complaints
    List<Complaint> findByDepartmentIgnoreCaseOrderBySubmittedAtDesc(
        String department
    );

    // Department statistics
    long countByDepartmentIgnoreCase(String department);

    long countByDepartmentIgnoreCaseAndStatusIgnoreCase(
        String department,
        String status
    );

    // Public tracking-code lookup
    Optional<Complaint> findByTrackingCode(String trackingCode);
}
