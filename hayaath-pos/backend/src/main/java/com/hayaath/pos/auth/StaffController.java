package com.hayaath.pos.auth;

import com.hayaath.pos.common.ApiException;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final StaffRepository repo;
    private final Sessions sessions;

    public StaffController(StaffRepository repo, Sessions sessions) {
        this.repo = repo;
        this.sessions = sessions;
    }

    @GetMapping
    public List<Staff> list() {
        Auth.require(Role.ADMIN);
        return repo.findAll();
    }

    @PostMapping
    public Staff create(@RequestBody Staff s) {
        Auth.require(Role.ADMIN);
        s.setId(null);
        check(s, true);
        return repo.save(s);
    }

    @PutMapping("/{id}")
    public Staff update(@PathVariable Long id, @RequestBody Staff body) {
        Staff me = Auth.require(Role.ADMIN);
        Staff s = repo.findById(id).orElseThrow(() -> ApiException.notFound("Staff"));
        if (me.getId().equals(id) && (!body.isActive() || body.getRole() != Role.ADMIN))
            throw ApiException.bad("You cannot remove your own admin access");
        s.setName(body.getName());
        s.setRole(body.getRole());
        s.setActive(body.isActive());
        if (body.getPin() != null && !body.getPin().isBlank() && !body.getPin().equals(s.getPin())) {
            body.setName(s.getName());
            check(body, true);
            s.setPin(body.getPin());
        }
        if (!s.isActive()) sessions.closeAllFor(id);
        return repo.save(s);
    }

    private void check(Staff s, boolean newPin) {
        if (s.getName() == null || s.getName().isBlank()) throw ApiException.bad("Name is required");
        if (s.getRole() == null) throw ApiException.bad("Role is required");
        if (newPin) {
            if (s.getPin() == null || !s.getPin().matches("\\d{4,6}")) throw ApiException.bad("PIN must be 4 to 6 digits");
            if (repo.existsByPin(s.getPin())) throw ApiException.bad("That PIN is already used by someone else");
        }
    }
}
