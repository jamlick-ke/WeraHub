package controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import Util.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class LoginServletTest {
    @Test
    void missingEmailRedirectsToInvalidCredentials() throws Exception {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        when(request.getParameter("email")).thenReturn("not-an-email");
        when(request.getParameter("password")).thenReturn("whatever123");

        new LoginServlet().doPost(request, response);

        verify(response).sendRedirect("login.html?error=invalid_credentials");
    }

    @Test
    void lockedAccountShortCircuitsBeforeDatabaseAccess() throws Exception {
        // Use a unique email so this test does not interfere with the shared limiter elsewhere.
        String email = "locked-user@example.com";
        for (int i = 0; i < 10; i++) {
            LoginRateLimiter.SHARED.recordFailure(email);
        }

        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        when(request.getParameter("email")).thenReturn(email);
        when(request.getParameter("password")).thenReturn("whatever123");

        try {
            new LoginServlet().doPost(request, response);
            verify(response).sendRedirect("login.html?error=locked");
        } finally {
            LoginRateLimiter.SHARED.reset(email);
        }
    }
}
