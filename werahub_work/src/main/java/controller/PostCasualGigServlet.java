package controller;

import Util.Database;
import Util.InputValidator;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Types;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class PostCasualGigServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("userEmail") == null) {
            response.sendRedirect("login.html");
            return;
        }

        CasualGigForm form = CasualGigForm.from(request);
        if (!form.isValid()) {
            response.sendRedirect("personal_dashboard.html?error=invalid_gig");
            return;
        }

        String sqlInsert = "INSERT INTO JEFF.WH_CASUAL_GIGS ("
                + " EMPLOYER_EMAIL, GIG_TITLE, GIG_DESCRIPTION, WORKERS_NEEDED, "
                + " PAY_PER_HEAD, LOCATION_MODE, TARGET_LOCATION, POSTER_TYPE, ENTERPRISE_ID"
                + ") VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try {
            try (Connection conn = Database.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sqlInsert)) {
                pstmt.setString(1, (String) session.getAttribute("userEmail"));
                pstmt.setString(2, form.title);
                pstmt.setString(3, form.description);
                pstmt.setInt(4, form.workersNeeded);
                pstmt.setBigDecimal(5, form.payPerHead);
                pstmt.setString(6, form.locationMode);
                pstmt.setString(7, form.targetLocation);
                pstmt.setString(8, session.getAttribute("enterpriseId") != null ? "ENTERPRISE" : "INDIVIDUAL");

                Object enterpriseId = session.getAttribute("enterpriseId");
                if (enterpriseId instanceof Integer) {
                    pstmt.setInt(9, (Integer) enterpriseId);
                } else {
                    pstmt.setNull(9, Types.INTEGER);
                }

                int rowsInserted = pstmt.executeUpdate();
                response.sendRedirect(rowsInserted > 0
                        ? "personal_dashboard.html?status=gig_broadcasted"
                        : "personal_dashboard.html?status=posting_failed");
            }
        } catch (Exception e) {
            log("Gig posting failed", e);
            response.sendRedirect("personal_dashboard.html?status=server_unavailable");
        }
    }

    private static final class CasualGigForm {
        private final String title;
        private final String description;
        private final Integer workersNeeded;
        private final BigDecimal payPerHead;
        private final String locationMode;
        private final String targetLocation;

        private CasualGigForm(
                String title,
                String description,
                Integer workersNeeded,
                BigDecimal payPerHead,
                String locationMode,
                String targetLocation) {
            this.title = title;
            this.description = description;
            this.workersNeeded = workersNeeded;
            this.payPerHead = payPerHead;
            this.locationMode = locationMode;
            this.targetLocation = targetLocation;
        }

        private static CasualGigForm from(HttpServletRequest request) {
            String locationMode = InputValidator.requiredShortText(request.getParameter("locationMode")).orElse(null);
            String targetLocation = InputValidator.requiredShortText(request.getParameter("targetLocation"))
                    .orElse("CURRENT_GPS");

            return new CasualGigForm(
                    InputValidator.requiredShortText(request.getParameter("gigTitle")).orElse(null),
                    InputValidator.optionalLongText(request.getParameter("gigDescription")).orElse(null),
                    InputValidator.positiveInt(request.getParameter("workersNeeded"), 1, 500).orElse(null),
                    InputValidator.positiveMoney(request.getParameter("payPerHead")).orElse(null),
                    locationMode,
                    targetLocation);
        }

        private boolean isValid() {
            return title != null
                    && description != null
                    && workersNeeded != null
                    && payPerHead != null
                    && locationMode != null
                    && targetLocation != null
                    && (locationMode.equals("CURRENT_GPS") || locationMode.equals("CUSTOM_TARGET"));
        }
    }
}
