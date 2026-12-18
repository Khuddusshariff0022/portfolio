package com.hayaath.pos.auth;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/** Login tokens kept in memory. Restarting the server signs everyone out. */
@Service
public class Sessions {
    private final Map<String, Long> tokens = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public String open(Long staffId) {
        byte[] b = new byte[24];
        random.nextBytes(b);
        String token = HexFormat.of().formatHex(b);
        tokens.put(token, staffId);
        return token;
    }

    public Long staffId(String token) { return token == null ? null : tokens.get(token); }

    public void close(String token) { if (token != null) tokens.remove(token); }

    public void closeAllFor(Long staffId) { tokens.values().removeIf(staffId::equals); }
}
