package com.example.blog.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class ReadingProgressBuffer {

    private static final String DIRTY_SET_KEY = "reading-progress:dirty";
    private static final String HASH_KEY_PREFIX = "reading-progress:pending:";
    private static final String SECONDS_FIELD = "seconds";
    private static final String PERCENT_FIELD = "percent";

    private final StringRedisTemplate redisTemplate;

    public ReadingProgressBuffer(StringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public void recordHeartbeat(Long userId, Long articleId, int secondsDelta, int positionPercent) {
        String hashKey = hashKey(userId, articleId);
        redisTemplate.opsForHash().increment(hashKey, SECONDS_FIELD, secondsDelta);
        bumpMaxPercent(hashKey, positionPercent);
        redisTemplate.opsForSet().add(DIRTY_SET_KEY, memberKey(userId, articleId));
    }

    public Snapshot readPending(Long userId, Long articleId) {
        String hashKey = hashKey(userId, articleId);
        return new Snapshot(readIntField(hashKey, SECONDS_FIELD), readIntField(hashKey, PERCENT_FIELD));
    }

    public List<Target> dirtyTargets() {
        Set<String> members = redisTemplate.opsForSet().members(DIRTY_SET_KEY);
        if (members == null || members.isEmpty()) {
            return List.of();
        }
        return members.stream().map(Target::parse).toList();
    }

    public Snapshot drain(Target target) {
        String hashKey = hashKey(target.userId(), target.articleId());
        Snapshot snapshot = readPending(target.userId(), target.articleId());
        if (snapshot.seconds() != 0) {
            redisTemplate.opsForHash().increment(hashKey, SECONDS_FIELD, -((long) snapshot.seconds()));
        }
        redisTemplate.opsForSet().remove(DIRTY_SET_KEY, memberKey(target.userId(), target.articleId()));
        return snapshot;
    }

    private void bumpMaxPercent(String hashKey, int positionPercent) {
        int current = readIntField(hashKey, PERCENT_FIELD);
        if (positionPercent > current) {
            redisTemplate.opsForHash().put(hashKey, PERCENT_FIELD, String.valueOf(positionPercent));
        }
    }

    private int readIntField(String hashKey, String field) {
        Object value = redisTemplate.opsForHash().get(hashKey, field);
        return value == null ? 0 : Integer.parseInt(value.toString());
    }

    private String hashKey(Long userId, Long articleId) {
        return HASH_KEY_PREFIX + userId + ":" + articleId;
    }

    private String memberKey(Long userId, Long articleId) {
        return userId + ":" + articleId;
    }

    public record Snapshot(int seconds, int percent) {
    }

    public record Target(Long userId, Long articleId) {
        static Target parse(String member) {
            String[] parts = member.split(":");
            return new Target(Long.parseLong(parts[0]), Long.parseLong(parts[1]));
        }
    }
}
