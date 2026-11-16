package lk.vortex.filter;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lk.vortex.entity.User;

import java.io.IOException;

@WebFilter(filterName = "AdminAuthFilter", urlPatterns = {"/admin/*", "/api/admin/*"})
public class AdminAuthFilter implements Filter {

    public static final int SUPER_ADMIN_ROLE_ID = 1;
    public static final int ADMIN_ROLE_ID = 2;

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String path = httpRequest.getRequestURI();
        String contextPath = httpRequest.getContextPath();
        String relativePath = path.substring(contextPath.length());

        if (relativePath.equals("/admin/admin-login.html") ||
            relativePath.equals("/admin/admin.css") ||
            relativePath.equals("/admin/admin.js") ||
            relativePath.equals("/api/admin/login") ||
            relativePath.equals("/api/admin/check")) {
            chain.doFilter(request, response);
            return;
        }

        HttpSession session = httpRequest.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("user") : null;
        if (user == null && session != null) {
            user = (User) session.getAttribute("admin");
        }

        boolean hasAdminRole = user != null && user.getRole() != null &&
                (user.getRole().getId() == SUPER_ADMIN_ROLE_ID || user.getRole().getId() == ADMIN_ROLE_ID);

        if (!hasAdminRole) {
            if (relativePath.startsWith("/api/admin/")) {
                httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                httpResponse.setContentType("application/json");
                httpResponse.setCharacterEncoding("UTF-8");
                httpResponse.getWriter().write("{\"status\":false,\"message\":\"Access denied: Administrator privileges required\"}");
            } else {
                httpResponse.sendRedirect(contextPath + "/admin/admin-login.html");
            }
            return;
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
    }
}
