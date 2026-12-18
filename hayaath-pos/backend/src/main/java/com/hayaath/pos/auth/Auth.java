package com.hayaath.pos.auth;

import com.hayaath.pos.common.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Who is calling, as set by {@link AuthInterceptor}. */
public final class Auth {
    static final String ATTR = "pos.staff";
    private Auth() {}

    public static Staff current() {
        HttpServletRequest req = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        return (Staff) req.getAttribute(ATTR);
    }

    /** Throws 403 unless the caller has one of the roles. */
    public static Staff require(Role... roles) {
        Staff s = current();
        if (s == null || Arrays.stream(roles).noneMatch(r -> r == s.getRole())) throw ApiException.forbidden();
        return s;
    }
}
