package controller;

import Util.Database;
import Util.InputValidator;
import Util.LoginRateLimiter;
import Util.PasswordUtil;
import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class ForgotPasswordServlet extends HttpServlet {
    private static final long serialVersionUID = 1L;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");

        String email = InputValidator.normalizeEmail(request.getParameter("email")).orElse(null);
        String newPlainPassword = request.getParameter("newPassword");
        if (email == null || !InputValidator.isStrongPassword(newPlainPassword)) {
            response.sendRedirect("forgot_password.html?error=invalid_input");
            return;
        }

        String resetSql = "UPDATE JEFF.WH_USERS SET PASSWORD = ? WHERE EMAIL = ?";

        try {
            try (Connection conn = Database.getConnection();
                 PreparedStatement pstmt = conn.prepareStatement(resetSql)) {
                pstmt.setString(1, PasswordUtil.hashPassword(newPlainPassword));
                pstmt.setString(2, email);

                int rowsUpdated = pstmt.executeUpdate();
                if (rowsUpdated > 0) {
                    // A successful reset clears any lockout so the user can log in immediately.
                    LoginRateLimiter.SHARED.reset(email);
                    response.sendRedirect("login.html?reset=success");
                } else {
                    response.sendRedirect("forgot_password.html?error=email_not_found");
                }
            }
        } catch (SQLException e) {
            log("Password reset failed", e);
            response.sendRedirect("forgot_password.html?error=server_unavailable");
        }
    }
}
