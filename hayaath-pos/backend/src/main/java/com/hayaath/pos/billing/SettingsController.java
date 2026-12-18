package com.hayaath.pos.billing;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/settings")
public class SettingsController {
    private final SettingsRepository repo;
    private final Events events;

    public SettingsController(SettingsRepository repo, Events events) {
        this.repo = repo;
        this.events = events;
    }

    @GetMapping
    public Settings get() { return repo.get(); }

    @PutMapping
    public Settings update(@RequestBody Settings s) {
        Auth.require(Role.ADMIN);
        if (s.getNextBillNo() < 1) throw ApiException.bad("Next bill number must be 1 or more");
        s.setId(1L);
        Settings saved = repo.save(s);
        events.send(Events.SETTINGS);
        return saved;
    }
}
