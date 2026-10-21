package com.flowforge.flowforge.config;

import com.flowforge.flowforge.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

// This interceptor checks if the user is logged in before letting them access protected pages
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String uri = request.getRequestURI();

        // 1. Let public pages and static files (CSS, login, register) pass through without login
        if (uri.startsWith("/style.css") || uri.startsWith("/favicon.ico") || uri.startsWith("/images/")
                || uri.equals("/") || uri.equals("/home")
                || uri.startsWith("/login") || uri.startsWith("/register") || uri.startsWith("/error")) {
            return true;
        }

        // 2. Check if an active session exists with our "user" object
        HttpSession session = request.getSession(false);
        User user = (session != null) ? (User) session.getAttribute("user") : null;

        // 3. If not logged in, redirect them back to the login page
        if (user == null) {
            response.sendRedirect("/login");
            return false;
        }

        // 4. Attach the user object to the request so views can display their username/role
        request.setAttribute("currentUser", user);
        return true;
    }
}
