package com.hayaath.pos.auth;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<Staff, Long> {
    Optional<Staff> findByPinAndActiveTrue(String pin);
    boolean existsByPin(String pin);
}
