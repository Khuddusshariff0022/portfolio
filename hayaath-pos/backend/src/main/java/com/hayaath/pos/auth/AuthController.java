package com.hayaath.pos.auth;

import com.hayaath.pos.common.ApiException;
import jakarta.validation.constraints.NotBlank;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final StaffRepository staff;
    private final Sessions sessions;

    public AuthController(StaffRepository staff, Sessions sessions) {
        this.staff = staff;
        this.sessions = sessions;
    }

    public record LoginRequest(@NotBlank String pin) {}

    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest req) {
        Staff s = staff.findByPinAndActiveTrue(req.pin().trim())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Wrong PIN"));
        return Map.of("token", sessions.open(s.getId()), "staff", s);
    }

    @GetMapping("/me")
    public Staff me() { return Auth.current(); }

    @PostMapping("/logout")
    public void logout(@RequestHeader("X-Auth-Token") String token) { sessions.close(token); }
}
