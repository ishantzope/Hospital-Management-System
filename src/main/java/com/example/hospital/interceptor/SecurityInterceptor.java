package com.example.hospital.interceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class SecurityInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        HttpSession session = request.getSession(false);
        String uri = request.getRequestURI();

        if (uri.startsWith("/admin")) {
            if (session == null || session.getAttribute("admin") == null) {
                response.sendRedirect("/login");
                return false;
            }
        } else if (uri.startsWith("/patient")) {
            if (session == null || session.getAttribute("patient") == null) {
                response.sendRedirect("/login");
                return false;
            }
        }
        return true;
    }
}
