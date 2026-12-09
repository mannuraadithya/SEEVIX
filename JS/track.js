document.addEventListener("DOMContentLoaded", () => {

    if (window.lucide) {
        lucide.createIcons();
    }

    const API_URL = "http://localhost:8080/api/complaints/public-track";

    const trackForm = document.getElementById("trackForm");
    const complaintInput = document.getElementById("complaintId");
    const resultSection = document.getElementById("resultSection");
    const emptyState = document.getElementById("emptyState");
    const errorMessage = document.getElementById("errorMessage");
    const errorText = document.getElementById("errorText");

    if (!trackForm || !complaintInput) {
        console.error("Tracking form or Complaint ID input is missing.");
        return;
    }

    const trackButton = trackForm.querySelector("button[type='submit']");


    // =====================================
    // DISPLAY ERROR
    // =====================================

    function showError(message) {

        if (errorText) {
            errorText.textContent = message;
        }

        errorMessage?.classList.remove("hidden");
        resultSection?.classList.add("hidden");
        emptyState?.classList.add("hidden");
    }


    function clearError() {
        errorMessage?.classList.add("hidden");
    }


    // =====================================
    // FORMAT DATE
    // =====================================

    function formatDate(dateValue) {

        if (!dateValue) {
            return "Not available";
        }

        const date = new Date(dateValue);

        if (isNaN(date.getTime())) {
            return "Not available";
        }

        return date.toLocaleString("en-IN", {
            day: "numeric",
            month: "long",
            year: "numeric",
            hour: "2-digit",
            minute: "2-digit"
        });
    }


    // =====================================
    // SET TEXT SAFELY
    // =====================================

    function setText(elementId, value, fallback = "Not available") {

        const element = document.getElementById(elementId);

        if (!element) {
            return;
        }

        element.textContent =
            value !== null && value !== undefined && value !== ""
                ? value
                : fallback;
    }


    // =====================================
    // NORMALIZE COMPLAINT STATUS
    // =====================================

    function normalizeStatus(status) {

        const value = (status || "").toLowerCase().trim();

        if (value.includes("reject")) {
            return "Rejected";
        }

        if (value.includes("resolv") || value.includes("complet")) {
            return "Resolved";
        }

        if (value.includes("progress") || value.includes("working")) {
            return "In Progress";
        }

        if (
            value.includes("review") ||
            value.includes("accept") ||
            value.includes("verified")
        ) {
            return "Under Review";
        }

        return "Submitted";
    }


    // =====================================
    // UPDATE STATUS BADGE
    // =====================================

    function updateStatusBadge(status) {

        const badge = document.getElementById("statusBadge");

        if (!badge) {
            return;
        }

        badge.textContent = status;
        badge.className = "status-badge";

        badge.classList.add(
            status.toLowerCase().replace(/\s+/g, "-")
        );
    }


    // =====================================
    // UPDATE COMPLAINT TIMELINE
    // =====================================

    function updateTimeline(status) {

        const timeline = document.getElementById("timeline");

        if (!timeline) {
            return;
        }

        const items = timeline.querySelectorAll(".timeline-item");

        const stages = [
            "Submitted",
            "Under Review",
            "In Progress",
            "Resolved"
        ];

        const currentIndex =
            status === "Rejected"
                ? 1
                : stages.indexOf(status);

        items.forEach((item, index) => {

            item.classList.remove(
                "completed",
                "current",
                "active"
            );

            const marker = item.querySelector(".timeline-marker");

            if (!marker) {
                return;
            }

            marker.innerHTML = "";

            if (index < currentIndex) {

                item.classList.add("completed");

                const icon = document.createElement("i");
                icon.setAttribute("data-lucide", "check");

                marker.appendChild(icon);

            } else if (index === currentIndex) {

                item.classList.add("current", "active");

                const dot = document.createElement("span");
                dot.className = "timeline-current-dot";

                marker.appendChild(dot);
            }
        });

        if (window.lucide) {
            lucide.createIcons();
        }
    }


    // =====================================
    // DISPLAY COMPLAINT DETAILS
    // =====================================

    function displayComplaint(complaint) {

        const status = normalizeStatus(complaint.status);

        setText(
            "resultTitle",
            complaint.title,
            "Civic Complaint"
        );

        setText(
            "resultId",
            "Complaint ID: " + complaint.id
        );

        setText(
            "resultCategory",
            complaint.category
        );

        setText(
            "resultPriority",
            complaint.priority || complaint.aiPriority
        );

        setText(
            "resultDate",
            formatDate(complaint.submittedAt)
        );

        setText(
            "resultAddress",
            complaint.address
        );

        setText(
            "resultDescription",
            complaint.description,
            "No description provided."
        );


        // Department and authority

        setText(
            "resultDepartment",
            complaint.department || complaint.aiDepartment,
            "Department not assigned"
        );

        setText(
            "resultAuthority",
            complaint.authorityName || complaint.department || complaint.aiDepartment,
            "Authority not assigned"
        );


        // Officer review details

        setText(
            "resultReviewedBy",
            complaint.reviewedBy,
            "Not reviewed yet"
        );

        setText(
            "resultReviewDate",
            formatDate(complaint.reviewedAt)
        );

        setText(
            "resultReviewDecision",
            complaint.reviewDecision,
            "Pending review"
        );


        // Progress details

        setText(
            "resultProgress",
            complaint.progressRemarks,
            "No progress update yet"
        );

        setText(
            "resultProgressDate",
            formatDate(complaint.progressUpdatedAt)
        );


        // Resolution details

        setText(
            "resultResolution",
            complaint.resolutionRemarks,
            "Not resolved yet"
        );

        setText(
            "resultResolvedDate",
            formatDate(complaint.resolvedAt)
        );


        // Update UI

        updateStatusBadge(status);
        updateTimeline(status);

        resultSection?.classList.remove("hidden");
        emptyState?.classList.add("hidden");
        errorMessage?.classList.add("hidden");
    }


    // =====================================
    // TRACK COMPLAINT BY NUMERIC ID
    // =====================================

    async function trackComplaint(complaintId) {

        clearError();

        resultSection?.classList.add("hidden");
        emptyState?.classList.add("hidden");

        if (trackButton) {
            trackButton.disabled = true;
            trackButton.textContent = "Searching...";
        }

        try {

            const response = await fetch(
                `${API_URL}/${encodeURIComponent(complaintId)}`
            );

            if (response.status === 404) {
                throw new Error(
                    "Complaint ID not found. Please check the ID and try again."
                );
            }

            if (response.status === 401 || response.status === 403) {
                throw new Error(
                    "Public tracking is blocked by backend security. " +
                    "Allow GET /api/complaints/public-track/** without login."
                );
            }

            if (!response.ok) {
                throw new Error(
                    "Unable to retrieve complaint. Server error: " +
                    response.status
                );
            }

            const complaint = await response.json();

            if (!complaint || complaint.id === undefined) {
                throw new Error(
                    "Invalid complaint information received from the server."
                );
            }

            displayComplaint(complaint);

        } catch (error) {

            console.error("Complaint tracking error:", error);

            if (error instanceof TypeError) {

                showError(
                    "Unable to connect to SEEVIX. " +
                    "Check that the backend is running."
                );

            } else {

                showError(
                    error.message || "Could not track this complaint."
                );
            }

        } finally {

            if (trackButton) {
                trackButton.disabled = false;
                trackButton.textContent = "Track Complaint";
            }
        }
    }


    // =====================================
    // FORM SUBMISSION
    // =====================================

    trackForm.addEventListener("submit", event => {

        event.preventDefault();

        const complaintId = complaintInput.value.trim();

        if (!/^\d+$/.test(complaintId)) {

            showError(
                "Enter a numeric Complaint ID, for example 11."
            );

            return;
        }

        trackComplaint(complaintId);
    });

});