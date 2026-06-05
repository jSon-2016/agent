package com.example.agent.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 内存 Refresh Token 仓库（集成测试 / 无 Redis 回退）。
 */
public class InMemoryRefreshTokenRepository implements RefreshTokenRepository {

    private record ExpiringValue<T>(T value, Instant expiresAt) {
        boolean alive() {
            return Instant.now().isBefore(expiresAt);
        }
    }

    private final Map<String, ExpiringValue<RefreshTokenMetadata>> active = new ConcurrentHashMap<>();
    private final Map<String, ExpiringValue<String>> rotated = new ConcurrentHashMap<>();
    private final Map<String, ExpiringValue<String>> familyRevoked = new ConcurrentHashMap<>();
    private final Map<String, ExpiringValue<Set<String>>> userFamilies = new ConcurrentHashMap<>();

    @Override
    public void saveActive(String token, RefreshTokenMetadata metadata, Duration ttl) {
        active.put(token, new ExpiringValue<>(metadata, Instant.now().plus(ttl)));
    }

    @Override
    public Optional<RefreshTokenMetadata> findActive(String token) {
        ExpiringValue<RefreshTokenMetadata> entry = active.get(token);
        if (entry == null || !entry.alive()) {
            active.remove(token);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    @Override
    public void deleteActive(String token) {
        active.remove(token);
    }

    @Override
    public void markRotated(String token, String familyId, Duration ttl) {
        rotated.put(token, new ExpiringValue<>(familyId, Instant.now().plus(ttl)));
    }

    @Override
    public Optional<String> findRotatedFamily(String token) {
        ExpiringValue<String> entry = rotated.get(token);
        if (entry == null || !entry.alive()) {
            rotated.remove(token);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    @Override
    public void revokeFamily(String familyId, Duration ttl) {
        familyRevoked.put(familyId, new ExpiringValue<>("1", Instant.now().plus(ttl)));
    }

    @Override
    public boolean isFamilyRevoked(String familyId) {
        ExpiringValue<String> entry = familyRevoked.get(familyId);
        if (entry == null || !entry.alive()) {
            familyRevoked.remove(familyId);
            return false;
        }
        return true;
    }

    @Override
    public void trackUserFamily(String userId, String familyId, Duration ttl) {
        userFamilies.compute(userId, (k, existing) -> {
            Set<String> set = ConcurrentHashMap.newKeySet();
            if (existing != null && existing.alive()) {
                set.addAll(existing.value());
            }
            set.add(familyId);
            return new ExpiringValue<>(set, Instant.now().plus(ttl));
        });
    }

    @Override
    public Set<String> findUserFamilies(String userId) {
        ExpiringValue<Set<String>> entry = userFamilies.get(userId);
        if (entry == null || !entry.alive()) {
            userFamilies.remove(userId);
            return Set.of();
        }
        return Set.copyOf(entry.value());
    }

    @Override
    public void clearUserFamilies(String userId) {
        userFamilies.remove(userId);
    }
}
