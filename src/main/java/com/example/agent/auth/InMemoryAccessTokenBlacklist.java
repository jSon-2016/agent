package com.example.agent.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryAccessTokenBlacklist implements AccessTokenBlacklist {

    private record Entry(Instant expiresAt) {
        boolean alive() {
            return Instant.now().isBefore(expiresAt);
        }
    }

    private final Map<String, Entry> store = new ConcurrentHashMap<>();

    @Override
    public void blacklist(String jti, Duration ttl) {
        if (jti == null || jti.isBlank()) {
            return;
        }
        store.put(jti, new Entry(Instant.now().plus(ttl)));
    }

    @Override
    public boolean isBlacklisted(String jti) {
        if (jti == null || jti.isBlank()) {
            return false;
        }
        Entry entry = store.get(jti);
        if (entry == null || !entry.alive()) {
            store.remove(jti);
            return false;
        }
        return true;
    }
}
