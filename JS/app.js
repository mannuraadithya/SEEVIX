
document.addEventListener("DOMContentLoaded", () => {

    if (window.lucide) {
        lucide.createIcons();
    }

    // Citizen-specific dashboard endpoint
    const API_URL = "http://localhost:8080/api/complaints/my";

    let complaintsData = [];
    let complaintsChart = null;
    let chartRange = 7;

    // =========================================
    // NOTIFICATION
    // =========================================

    function showNotification(message) {
        let toast = document.querySelector(".seevix-toast");

        if (!toast) {
            toast = document.createElement("div");
            toast.className = "seevix-toast";
            document.body.appendChild(toast);
        }

        toast.textContent = message;
        toast.classList.add("show");

        setTimeout(() => {
            toast.classList.remove("show");
        }, 3000);
    }

    // =========================================
    // NAVIGATION
    // =========================================

    const reportButton = document.getElementById("reportButton");

    if (reportButton) {
        reportButton.addEventListener("click", () => {
            window.location.href = "report.html";
        });
    }

    const viewAllButton = document.getElementById("viewAllComplaints");

    if (viewAllButton) {
        viewAllButton.addEventListener("click", () => {
            window.location.href = "complaints.html";
        });
    }

    // =========================================
    // MOBILE SIDEBAR
    // =========================================

    const sidebar = document.querySelector(".sidebar");
    const menuButton = document.getElementById("mobileMenuButton");
    const overlay = document.getElementById("sidebarOverlay");

    function closeSidebar() {
        sidebar?.classList.remove("open");
        overlay?.classList.remove("active");
    }

    if (menuButton && sidebar && overlay) {

        menuButton.addEventListener("click", () => {
            sidebar.classList.toggle("open");
            overlay.classList.toggle("active");
        });

        overlay.addEventListener("click", closeSidebar);

        document.querySelectorAll(".nav-link").forEach(link => {
            link.addEventListener("click", closeSidebar);
        });
    }

    // =========================================
    // NOTIFICATIONS BUTTON
    // =========================================

    const notificationButton = document.getElementById("notificationButton");

    if (notificationButton) {
        notificationButton.addEventListener("click", () => {
            showNotification("You have no new notifications.");
        });
    }

    // =========================================
    // PRIORITY FORMATTING
    // =========================================

    function getPriorityClass(priority) {
        const value = (priority || "").toLowerCase();

        if (value === "urgent") return "urgent";
        if (value === "high") return "high";
        if (value === "medium") return "medium";
        if (value === "low") return "low";

        return "medium";
    }

    // =========================================
    // STATUS FORMATTING
    // =========================================

    function getStatusClass(status) {
        const value = (status || "").toLowerCase();

        if (value.includes("resolved")) return "resolved";
        if (value.includes("progress") || value.includes("working")) return "progress";
        if (value.includes("review") || value.includes("verified")) return "review";

        return "pending";
    }

    // =========================================
    // DASHBOARD STATISTICS
    // =========================================

    function updateStatistics(dashboard) {

        const totalElement = document.getElementById("totalIssues");
        const pendingElement = document.getElementById("pendingIssues");
        const resolvedElement = document.getElementById("resolvedIssues");
        const aiElement = document.getElementById("aiIssues");

        if (totalElement) {
            totalElement.textContent =
                Number(dashboard.total || 0).toLocaleString();
        }

        if (pendingElement) {
            const pending =
                Number(dashboard.pending || 0) +
                Number(dashboard.underReview || 0);

            pendingElement.textContent = pending.toLocaleString();
        }

        if (resolvedElement) {
            resolvedElement.textContent =
                Number(dashboard.resolved || 0).toLocaleString();
        }

        // AI analysis count is not currently stored separately.
        if (aiElement) {
            aiElement.textContent = "—";
        }
    }

    // =========================================
    // RECENT COMPLAINTS
    // =========================================

    function displayRecentComplaints(complaints) {

        const table = document.getElementById("complaintTable");

        if (!table) return;

        table.innerHTML = "";

        if (!complaints.length) {

            const row = document.createElement("tr");
            const cell = document.createElement("td");

            cell.colSpan = 4;
            cell.textContent = "No complaints have been submitted yet.";
            cell.style.textAlign = "center";
            cell.style.padding = "25px";

            row.appendChild(cell);
            table.appendChild(row);

            return;
        }

        const recentComplaints = [...complaints].sort((a, b) => {
            return new Date(b.submittedAt || 0) -
                   new Date(a.submittedAt || 0);
        });

        recentComplaints.slice(0, 5).forEach(complaint => {

            const row = document.createElement("tr");

            // Complaint title and ID
            const complaintCell = document.createElement("td");

            const title = document.createElement("strong");
            title.textContent = complaint.title || "Untitled Complaint";

            const id = document.createElement("small");
            id.textContent = "#" + complaint.id;

            complaintCell.append(title, id);

            // Category
            const categoryCell = document.createElement("td");
            categoryCell.textContent =
                complaint.category || "Uncategorised";

            // Priority
            const priorityCell = document.createElement("td");

            const priority = document.createElement("span");
            priority.className =
                "priority " + getPriorityClass(complaint.priority);

            priority.textContent =
                complaint.priority || "Not specified";

            priorityCell.appendChild(priority);

            // Status
            const statusCell = document.createElement("td");

            const status = document.createElement("span");
            status.className =
                "status " + getStatusClass(complaint.status);

            status.textContent = complaint.status || "Submitted";

            statusCell.appendChild(status);

            row.append(
                complaintCell,
                categoryCell,
                priorityCell,
                statusCell
            );

            table.appendChild(row);
        });
    }

    // =========================================
    // COMPLAINT ANALYTICS CHART
    // =========================================

    function getDateKey(date) {
        const year = date.getFullYear();
        const month = String(date.getMonth() + 1).padStart(2, "0");
        const day = String(date.getDate()).padStart(2, "0");

        return `${year}-${month}-${day}`;
    }

    function createChartData(range) {

        const labels = [];
        const submittedCounts = [];
        const pendingCounts = [];
        const resolvedCounts = [];

        for (let i = range - 1; i >= 0; i--) {

            const date = new Date();
            date.setDate(date.getDate() - i);

            const key = getDateKey(date);

            labels.push(
                range === 7
                    ? date.toLocaleDateString("en", {
                        weekday: "short"
                    })
                    : date.toLocaleDateString("en", {
                        day: "numeric",
                        month: "short"
                    })
            );

            const dayComplaints = complaintsData.filter(complaint => {

                if (!complaint.submittedAt) return false;

                const submittedDate =
                    new Date(complaint.submittedAt);

                if (isNaN(submittedDate.getTime())) return false;

                return getDateKey(submittedDate) === key;
            });

            submittedCounts.push(dayComplaints.length);

            pendingCounts.push(
                dayComplaints.filter(c =>
                    ["submitted", "under review"].includes(
                        (c.status || "").toLowerCase()
                    )
                ).length
            );

            resolvedCounts.push(
                dayComplaints.filter(c =>
                    (c.status || "").toLowerCase() === "resolved"
                ).length
            );
        }

        return {
            labels,
            submittedCounts,
            pendingCounts,
            resolvedCounts
        };
    }

    function renderChart(range = 7) {

        const canvas = document.getElementById("complaintsChart");

        if (!canvas || !window.Chart) return;

        const chartData = createChartData(range);

        if (complaintsChart) {
            complaintsChart.destroy();
        }

        complaintsChart = new Chart(canvas, {

            type: "line",

            data: {
                labels: chartData.labels,

                datasets: [
                    {
                        label: "Complaints Submitted",
                        data: chartData.submittedCounts,
                        borderColor: "#2563eb",
                        backgroundColor: "rgba(37, 99, 235, 0.08)",
                        borderWidth: 2.5,
                        tension: 0.4,
                        fill: true,
                        pointRadius: 3,
                        pointHoverRadius: 6
                    },
                    {
                        label: "Pending",
                        data: chartData.pendingCounts,
                        borderColor: "#f59e0b",
                        backgroundColor: "rgba(245, 158, 11, 0.05)",
                        borderWidth: 2,
                        tension: 0.4,
                        fill: false,
                        pointRadius: 3,
                        pointHoverRadius: 6
                    },
                    {
                        label: "Resolved",
                        data: chartData.resolvedCounts,
                        borderColor: "#38bdf8",
                        backgroundColor: "rgba(56, 189, 248, 0.05)",
                        borderWidth: 2,
                        tension: 0.4,
                        fill: false,
                        pointRadius: 3,
                        pointHoverRadius: 6
                    }
                ]
            },

            options: {
                responsive: true,
                maintainAspectRatio: false,

                interaction: {
                    intersect: false,
                    mode: "index"
                },

                animation: {
                    duration: 800
                },

                plugins: {
                    legend: {
                        display: true,
                        position: "bottom"
                    },

                    tooltip: {
                        backgroundColor: "#172033",
                        padding: 12,
                        cornerRadius: 8
                    }
                },

                scales: {
                    x: {
                        grid: {
                            display: false
                        },
                        ticks: {
                            color: "#8993a5",
                            maxRotation: 0,
                            autoSkip: true,
                            maxTicksLimit: 8
                        },
                        border: {
                            display: false
                        }
                    },

                    y: {
                        beginAtZero: true,
                        ticks: {
                            precision: 0,
                            color: "#8993a5"
                        },
                        grid: {
                            color: "#f0f2f7"
                        },
                        border: {
                            display: false
                        }
                    }
                }
            }
        });
    }

    // =========================================
    // CHART RANGE CONTROLS
    // =========================================

    document.querySelectorAll(".range-button").forEach(button => {

        button.addEventListener("click", () => {

            document.querySelectorAll(".range-button").forEach(btn => {
                btn.classList.remove("active");
            });

            button.classList.add("active");

            chartRange = Number(button.dataset.range) || 7;

            renderChart(chartRange);
        });
    });

    // =========================================
    // 3D STAT CARD INTERACTION
    // =========================================

    const statCards = document.querySelectorAll(".stat-card");

    statCards.forEach(card => {

        card.addEventListener("mousemove", event => {

            if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) {
                return;
            }

            const rect = card.getBoundingClientRect();

            const x = event.clientX - rect.left;
            const y = event.clientY - rect.top;

            const centerX = rect.width / 2;
            const centerY = rect.height / 2;

            const rotateX = ((y - centerY) / centerY) * -4;
            const rotateY = ((x - centerX) / centerX) * 4;

            card.style.transform =
                `perspective(800px) rotateX(${rotateX}deg) rotateY(${rotateY}deg) translateY(-4px)`;
        });

        card.addEventListener("mouseleave", () => {
            card.style.transform = "";
        });
    });

    // =========================================
    // LOAD CITIZEN DATA FROM SPRING BOOT
    // =========================================

    async function loadDashboard() {
    const table = document.getElementById("complaintTable");

    try {
        console.log("Loading citizen dashboard from:", API_URL);

        const response = await fetch(API_URL, {
            method: "GET",
            credentials: "include",
            headers: {
                "Accept": "application/json"
            }
        });

        console.log("Dashboard API status:", response.status);

        const responseText = await response.text();

        if (!response.ok) {
            console.error("Dashboard API error:", responseText);

            if (response.status === 401) {
                showNotification("Login session expired. Please log in again.");
            } else if (response.status === 403) {
                showNotification("This account does not have Citizen access.");
            } else {
                showNotification("Dashboard API error: " + response.status);
            }

            if (table) {
                table.innerHTML = `
                    <tr>
                        <td colspan="4" style="text-align:center;padding:25px;">
                            Could not load complaints. API returned ${response.status}.
                        </td>
                    </tr>
                `;
            }

            return;
        }

        const dashboard = JSON.parse(responseText);

        if (!dashboard || !Array.isArray(dashboard.complaints)) {
            console.error("Unexpected dashboard response:", dashboard);
            throw new Error("API response does not contain a complaints array.");
        }

        complaintsData = dashboard.complaints;

        updateStatistics(dashboard);
        displayRecentComplaints(complaintsData);
        renderChart(chartRange);

        console.log("Dashboard loaded. Complaints:", complaintsData);

    } catch (error) {
        console.error("Dashboard loading error:", error);

        if (table) {
            table.innerHTML = `
                <tr>
                    <td colspan="4" style="text-align:center;padding:25px;">
                        Unable to load complaints. Check the backend and login.
                    </td>
                </tr>
            `;
        }

        showNotification("Unable to load your Citizen dashboard.");
    }
}
    // =========================================
    // START
    // =========================================

    loadDashboard();

    console.log("SEEVIX Citizen dashboard initialized.");

});
