package controller;

import Util.Database;
import Util.InputValidator;
import Util.PasswordUtil;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class RegisterServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        RegistrationForm form = RegistrationForm.from(request);
        if (!form.isValid()) {
            response.sendRedirect("register.html?error=invalid_input");
            return;
        }

        try (Connection conn = Database.getConnection()) {
            // Enterprise sign-up writes two rows (user + enterprise); keep them atomic so a
            // half-registered enterprise can never exist.
            conn.setAutoCommit(false);
            try {
                insertUser(conn, form);
                if (form.isEnterprise()) {
                    insertEnterprise(conn, form);
                }
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }

            response.sendRedirect("login.html?registration=success");
        } catch (SQLIntegrityConstraintViolationException e) {
            response.sendRedirect("register.html?error=email_exists");
        } catch (Exception e) {
            log("Registration failed", e);
            response.sendRedirect("register.html?error=server_unavailable");
        }
    }

    private void insertUser(Connection conn, RegistrationForm form) throws SQLException {
        String sql = "INSERT INTO JEFF.WH_USERS "
                + "(EMAIL, FULL_NAME, PASSWORD, NATIONAL_ID, PHONE, LOCATION, ROLE) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, form.email);
            pstmt.setString(2, form.fullName);
            pstmt.setString(3, PasswordUtil.hashPassword(form.password));
            pstmt.setString(4, form.nationalId);
            pstmt.setString(5, form.phone);
            pstmt.setString(6, form.location);
            pstmt.setString(7, form.role);
            pstmt.executeUpdate();
        }
    }

    /**
     * For an enterprise sign-up the company name and business registration number are captured in
     * the same {@code fullName}/{@code nationalId} fields the form repurposes for that role.
     */
    private void insertEnterprise(Connection conn, RegistrationForm form) throws SQLException {
        String sql = "INSERT INTO JEFF.WH_ENTERPRISES "
                + "(COMPANY_NAME, ADMIN_EMAIL, BUSINESS_REGISTRATION_NUMBER) "
                + "VALUES (?, ?, ?)";
        try (PreparedStatement pstmt = conn.prepareStatement(sql)) {
            pstmt.setString(1, form.fullName);
            pstmt.setString(2, form.email);
            pstmt.setString(3, form.nationalId);
            pstmt.executeUpdate();
        }
    }

    private static final class RegistrationForm {
        private final String role;
        private final String fullName;
        private final String nationalId;
        private final String phone;
        private final String location;
        private final String email;
        private final String password;

        private RegistrationForm(
                String role,
                String fullName,
                String nationalId,
                String phone,
                String location,
                String email,
                String password) {
            this.role = role;
            this.fullName = fullName;
            this.nationalId = nationalId;
            this.phone = phone;
            this.location = location;
            this.email = email;
            this.password = password;
        }

        private static RegistrationForm from(HttpServletRequest request) {
            return new RegistrationForm(
                    InputValidator.role(request.getParameter("role")).orElse(null),
                    InputValidator.requiredShortText(request.getParameter("fullName")).orElse(null),
                    InputValidator.requiredShortText(request.getParameter("nationalIdOrReg")).orElse(null),
                    InputValidator.phone(request.getParameter("phone")).orElse(null),
                    InputValidator.requiredShortText(request.getParameter("location")).orElse(null),
                    InputValidator.normalizeEmail(request.getParameter("email")).orElse(null),
                    request.getParameter("password"));
        }

        private boolean isEnterprise() {
            return "ENTERPRISE".equals(role);
        }

        private boolean isValid() {
            return role != null
                    && fullName != null
                    && nationalId != null
                    && phone != null
                    && location != null
                    && email != null
                    && InputValidator.isStrongPassword(password);
        }
    }
}
