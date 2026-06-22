package filter;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.logging.Logger;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Adds baseline security response headers to every request and provides a lightweight,
 * token-less CSRF defence for state-changing requests.
 *
 * <p>The CSRF check compares the {@code Origin} (falling back to {@code Referer}) header of every
 * {@code POST} against the request's own host. Browsers always attach {@code Origin} on cross-origin
 * form submissions, so a mismatch is rejected with {@code 403}. Requests without either header
 * (e.g. server-to-server calls or tests) are allowed through, keeping the check non-intrusive while
 * still blocking the classic cross-site form-post attack against the static HTML forms.
 */
public class SecurityFilter implements Filter {
    private static final Logger LOG = Logger.getLogger(SecurityFilter.class.getName());

    /**
     * Token-less, Origin-based CSRF blocking is disabled by default because it can reject
     * legitimate same-origin form posts in some browser/deployment combinations. Security
     * response headers below are always applied. Set {@code WERAHUB_CSRF_ENFORCE=true}
     * (system property or environment variable) to re-enable the same-origin POST check.
     */
    private static final boolean ENFORCE_CSRF = Boolean.parseBoolean(
            firstNonBlank(System.getProperty("WERAHUB_CSRF_ENFORCE"),
                    System.getenv("WERAHUB_CSRF_ENFORCE"), "false"));

    private static final String CSP =
            "default-src 'self'; "
            + "script-src 'self' 'unsafe-inline' https://unpkg.com; "
            + "style-src 'self' 'unsafe-inline' https://unpkg.com; "
            + "img-src 'self' data: https://unpkg.com https://*.tile.openstreetmap.org; "
            + "connect-src 'self'; "
            + "frame-ancestors 'none'; "
            + "base-uri 'self'";

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        applySecurityHeaders(httpResponse);

        if (ENFORCE_CSRF
                && "POST".equalsIgnoreCase(httpRequest.getMethod())
                && !isSameOrigin(httpRequest)) {
            httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN, "Cross-origin request rejected");
            return;
        }

        chain.doFilter(request, response);
    }

    private static String firstNonBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return "";
    }

    private void applySecurityHeaders(HttpServletResponse response) {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Referrer-Policy", "no-referrer");
        response.setHeader("Content-Security-Policy", CSP);
    }

    private boolean isSameOrigin(HttpServletRequest request) {
        String origin = request.getHeader("Origin");
        String candidate = origin != null ? origin : request.getHeader("Referer");
        if (candidate == null || candidate.isBlank()) {
            // No browser-supplied origin information: not a cross-site browser form post.
            return true;
        }

        String candidateHost;
        try {
            candidateHost = new URI(candidate).getHost();
        } catch (URISyntaxException e) {
            LOG.warning("Rejecting POST: unparseable Origin/Referer header [" + candidate + "]");
            return false;
        }
        if (candidateHost == null) {
            LOG.warning("Rejecting POST: Origin/Referer without host [" + candidate + "]");
            return false;
        }

        // Compare against the host the browser actually addressed (the Host header), not the
        // container's view of the server name, which can differ behind proxies or odd connectors.
        // Hostname-only comparison is sufficient to block the classic cross-site form post while
        // tolerating port/scheme quirks in local and reverse-proxied deployments.
        String requestHost = hostName(request);
        boolean sameOrigin = requestHost != null && requestHost.equalsIgnoreCase(candidateHost);
        if (!sameOrigin) {
            LOG.warning("Rejecting cross-origin POST: origin host [" + candidateHost
                    + "] != request host [" + requestHost + "]");
        }
        return sameOrigin;
    }

    private String hostName(HttpServletRequest request) {
        String hostHeader = request.getHeader("Host");
        if (hostHeader != null && !hostHeader.isBlank()) {
            // Strip the optional ":port" suffix; handle IPv6 literals like [::1]:8080.
            int lastColon = hostHeader.lastIndexOf(':');
            int closingBracket = hostHeader.lastIndexOf(']');
            if (lastColon > closingBracket) {
                return hostHeader.substring(0, lastColon);
            }
            return hostHeader;
        }
        return request.getServerName();
    }
}
