package com.hayaath.pos.billing;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SettingsRepository extends JpaRepository<Settings, Long> {
    default Settings get() { return findById(1L).orElseGet(() -> save(new Settings())); }
}
