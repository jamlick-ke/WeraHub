package controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

/**
 * Validation-path tests that confirm bad input is rejected with the expected redirect <em>before</em>
 * any database access is attempted (so they run without an Oracle instance).
 */
class RegisterServletTest {
    @Test
    void rejectsInvalidInputWithoutTouchingDatabase() throws Exception {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        // Missing every required field -> RegistrationForm.isValid() is false.
        when(request.getParameter(Mockito.anyString())).thenReturn(null);

        new RegisterServlet().doPost(request, response);

        verify(response).sendRedirect("register.html?error=invalid_input");
    }

    @Test
    void rejectsWeakPassword() throws Exception {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        when(request.getParameter("role")).thenReturn("WORKER");
        when(request.getParameter("fullName")).thenReturn("Jane Doe");
        when(request.getParameter("nationalIdOrReg")).thenReturn("12345678");
        when(request.getParameter("phone")).thenReturn("+254712345678");
        when(request.getParameter("location")).thenReturn("Nairobi");
        when(request.getParameter("email")).thenReturn("jane@example.com");
        when(request.getParameter("password")).thenReturn("short"); // < 8 chars

        new RegisterServlet().doPost(request, response);

        verify(response).sendRedirect("register.html?error=invalid_input");
    }
}
