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

public class PostGigServlet extends HttpServlet {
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

        EnterpriseGigForm form = EnterpriseGigForm.from(request);
        if (!form.isValid()) {
            response.sendRedirect("enterprise_dashboard.html?error=invalid_gig");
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
                pstmt.setInt(4, form.headcount);
                pstmt.setBigDecimal(5, form.fixedPay);
                pstmt.setString(6, form.gigType);
                pstmt.setString(7, form.locationName);
                pstmt.setString(8, "ENTERPRISE");

                Object enterpriseId = session.getAttribute("enterpriseId");
                if (enterpriseId instanceof Integer) {
                    pstmt.setInt(9, (Integer) enterpriseId);
                } else {
                    pstmt.setNull(9, Types.INTEGER);
                }

                int rowsInserted = pstmt.executeUpdate();
                response.sendRedirect(rowsInserted > 0
                        ? "enterprise_dashboard.html?status=gig_broadcasted"
                        : "enterprise_dashboard.html?status=posting_failed");
            }
        } catch (Exception e) {
            log("Enterprise gig posting failed", e);
            response.sendRedirect("enterprise_dashboard.html?status=server_unavailable");
        }
    }

    private static final class EnterpriseGigForm {
        private final String gigType;
        private final String title;
        private final String description;
        private final String locationName;
        private final Integer headcount;
        private final BigDecimal fixedPay;

        private EnterpriseGigForm(
                String gigType,
                String title,
                String description,
                String locationName,
                Integer headcount,
                BigDecimal fixedPay) {
            this.gigType = gigType;
            this.title = title;
            this.description = description;
            this.locationName = locationName;
            this.headcount = headcount;
            this.fixedPay = fixedPay;
        }

        private static EnterpriseGigForm from(HttpServletRequest request) {
            return new EnterpriseGigForm(
                    InputValidator.requiredShortText(request.getParameter("gigType")).orElse(null),
                    InputValidator.requiredShortText(request.getParameter("title")).orElse(null),
                    InputValidator.optionalLongText(request.getParameter("description")).orElse(null),
                    InputValidator.requiredShortText(request.getParameter("locationName")).orElse(null),
                    InputValidator.positiveInt(request.getParameter("headcount"), 1, 1_000).orElse(null),
                    InputValidator.positiveMoney(request.getParameter("fixedPay")).orElse(null));
        }

        private boolean isValid() {
            return gigType != null
                    && (gigType.equals("CASUAL_ENTERPRISE") || gigType.equals("EMPLOYABLE"))
                    && title != null
                    && description != null
                    && locationName != null
                    && headcount != null
                    && fixedPay != null;
        }
    }
}
