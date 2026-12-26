package in.jeeplatform.backend.auth;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Role check for every /api/admin path. It runs as a filter rather than per controller so that a new admin
 * endpoint, or a path that has no handler yet, is protected without anyone remembering to annotate it.
 */
@Component
public class AdminAccessFilter extends OncePerRequestFilter {

    private static final String ADMIN_ROLE = "ADMIN";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = normalise(request.getRequestURI());
        return !(path.equals("/api/admin") || path.startsWith("/api/admin/"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        SessionUser user = SessionUserAccess.find(request).orElse(null);
        if (user == null) {
            reject(response, HttpServletResponse.SC_UNAUTHORIZED, "UNAUTHENTICATED", "Sign in required");
        } else if (!ADMIN_ROLE.equals(user.role())) {
            reject(response, HttpServletResponse.SC_FORBIDDEN, "FORBIDDEN", "You do not have access to this");
        } else {
            chain.doFilter(request, response);
        }
    }

    // Case, repeated slashes and dot segments must not be a way around the prefix check.
    private static String normalise(String uri) {
        String decoded = URLDecoder.decode(uri.replace("+", "%2B"), StandardCharsets.UTF_8);
        String collapsed = decoded.replaceAll("/{2,}", "/").replace(" ", "%20");
        try {
            return URI.create(collapsed).normalize().getPath().toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException malformed) {
            // Anything we cannot parse is treated as an admin path, so it is checked rather than skipped.
            return "/api/admin/";
        }
    }

    private static void reject(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
