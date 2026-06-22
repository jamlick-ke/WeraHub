package filter;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class SecurityFilterTest {
    private final SecurityFilter filter = new SecurityFilter();

    private HttpServletRequest request(String method, String origin) {
        HttpServletRequest request = Mockito.mock(HttpServletRequest.class);
        when(request.getMethod()).thenReturn(method);
        when(request.getServerName()).thenReturn("werahub.example");
        when(request.getServerPort()).thenReturn(443);
        when(request.getHeader("Origin")).thenReturn(origin);
        return request;
    }

    @Test
    void alwaysSetsSecurityHeaders() throws Exception {
        HttpServletRequest request = request("GET", null);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(response).setHeader("X-Content-Type-Options", "nosniff");
        verify(response).setHeader("X-Frame-Options", "DENY");
        verify(response).setHeader(Mockito.eq("Content-Security-Policy"), Mockito.anyString());
        verify(chain).doFilter(request, response);
    }

    @Test
    void allowsSameOriginPost() throws Exception {
        HttpServletRequest request = request("POST", "https://werahub.example");
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(Mockito.anyInt(), Mockito.anyString());
    }

    @Test
    void allowsCrossOriginPostWhenEnforcementDisabled() throws Exception {
        // CSRF enforcement is opt-in (WERAHUB_CSRF_ENFORCE) and off by default, so even a
        // cross-origin POST passes through while the security headers are still applied.
        HttpServletRequest request = request("POST", "https://evil.example");
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(Mockito.anyInt(), Mockito.anyString());
        verify(response).setHeader("X-Frame-Options", "DENY");
    }

    @Test
    void allowsPostWithoutOriginInformation() throws Exception {
        HttpServletRequest request = request("POST", null);
        when(request.getHeader("Referer")).thenReturn(null);
        HttpServletResponse response = Mockito.mock(HttpServletResponse.class);
        FilterChain chain = Mockito.mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verify(response, never()).sendError(Mockito.anyInt(), Mockito.anyString());
    }
}
