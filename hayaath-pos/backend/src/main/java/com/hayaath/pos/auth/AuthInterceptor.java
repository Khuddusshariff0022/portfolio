package com.hayaath.pos.auth;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** Every /api call except login needs the header X-Auth-Token from a PIN login. */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final Sessions sessions;
    private final StaffRepository staff;

    public AuthInterceptor(Sessions sessions, StaffRepository staff) {
        this.sessions = sessions;
        this.staff = staff;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        if ("OPTIONS".equals(req.getMethod())) return true;
        Long id = sessions.staffId(req.getHeader("X-Auth-Token"));
        Staff s = id == null ? null : staff.findById(id).filter(Staff::isActive).orElse(null);
        if (s == null) {
            res.setStatus(401);
            res.setContentType("application/json");
            res.getWriter().write("{\"error\":\"Please log in\"}");
            return false;
        }
        req.setAttribute(Auth.ATTR, s);
        return true;
    }
}
