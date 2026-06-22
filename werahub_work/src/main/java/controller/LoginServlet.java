package controller;

import Util.Database;
import Util.InputValidator;
import Util.LoginRateLimiter;
import Util.PasswordUtil;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public class LoginServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.sendRedirect("login.html");
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String email = InputValidator.normalizeEmail(request.getParameter("email")).orElse(null);
        String password = request.getParameter("password");
        if (email == null || password == null || password.isBlank()) {
            response.sendRedirect("login.html?error=invalid_credentials");
            return;
        }

        if (LoginRateLimiter.SHARED.isLocked(email)) {
            response.sendRedirect("login.html?error=locked");
            return;
        }

        String sqlQuery = "SELECT u.EMAIL, u.FULL_NAME, u.PASSWORD, e.ENTERPRISE_ID, e.COMPANY_NAME "
                + "FROM JEFF.WH_USERS u "
                + "LEFT JOIN JEFF.WH_ENTERPRISES e ON u.EMAIL = e.ADMIN_EMAIL "
                + "WHERE u.EMAIL = ?";

        try {
            try (Connection conn = Database.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(sqlQuery)) {
                pstmt.setString(1, email);

                try (ResultSet rs = pstmt.executeQuery()) {
                    if (!rs.next() || !PasswordUtil.checkPassword(password, rs.getString("PASSWORD"))) {
                        rejectInvalidCredentials(response, email);
                        return;
                    }

                    LoginRateLimiter.SHARED.reset(email);
                    migrateLegacyPasswordIfNeeded(conn, email, password, rs.getString("PASSWORD"));
                    boolean enterprise = createSession(request, email, rs);
                    response.sendRedirect(enterprise
                            ? "enterprise_dashboard.html"
                            : "personal_dashboard.html");
                }
            }
        } catch (SQLException e) {
            log("Database error during login", e);
            response.sendRedirect("login.html?error=server_unavailable");
        }
    }

    /** Records the failed attempt and redirects with the remaining-attempt or lockout hint. */
    private void rejectInvalidCredentials(HttpServletResponse response, String email) throws IOException {
        int remaining = LoginRateLimiter.SHARED.recordFailure(email);
        if (remaining <= 0) {
            response.sendRedirect("login.html?error=max_trials_reached");
        } else {
            response.sendRedirect("login.html?error=invalid_credentials&remaining=" + remaining);
        }
    }

    /**
     * Establishes a fresh authenticated session (rotating the id to prevent fixation).
     *
     * @return {@code true} if the account administers an enterprise, used to route to the right
     *     dashboard.
     */
    private boolean createSession(HttpServletRequest request, String email, ResultSet rs) throws SQLException {
        HttpSession existingSession = request.getSession(false);
        if (existingSession != null) {
            existingSession.invalidate();
        }

        HttpSession session = request.getSession(true);
        session.setAttribute("userEmail", email);
        session.setAttribute("userName", rs.getString("FULL_NAME"));

        int enterpriseId = rs.getInt("ENTERPRISE_ID");
        if (!rs.wasNull()) {
            session.setAttribute("enterpriseId", enterpriseId);
            session.setAttribute("companyName", rs.getString("COMPANY_NAME"));
            session.setAttribute("posterType", "ENTERPRISE");
            return true;
        }

        session.setAttribute("posterType", "INDIVIDUAL");
        return false;
    }

    private void migrateLegacyPasswordIfNeeded(
            Connection conn, String email, String plainPassword, String storedPassword) throws SQLException {
        if (!PasswordUtil.needsRehash(storedPassword)) {
            return;
        }

        try (PreparedStatement pstmt =
                     conn.prepareStatement("UPDATE JEFF.WH_USERS SET PASSWORD = ? WHERE EMAIL = ?")) {
            pstmt.setString(1, PasswordUtil.hashPassword(plainPassword));
            pstmt.setString(2, email);
            pstmt.executeUpdate();
        }
    }
}
