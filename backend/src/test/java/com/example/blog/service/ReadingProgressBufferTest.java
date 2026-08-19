package com.example.blog.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReadingProgressBufferTest {

    @Mock private StringRedisTemplate redisTemplate;
    @Mock private HashOperations<String, Object, Object> hashOperations;
    @Mock private SetOperations<String, String> setOperations;

    private ReadingProgressBuffer buffer;

    @BeforeEach
    void setUp() {
        buffer = new ReadingProgressBuffer(redisTemplate);
    }

    @Test
    void recordHeartbeatIncrementsSecondsAndBumpsPercentWhenHigher() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(hashOperations.get("reading-progress:pending:1:9", "percent")).thenReturn("40");

        buffer.recordHeartbeat(1L, 9L, 15, 55);

        verify(hashOperations).increment("reading-progress:pending:1:9", "seconds", 15L);
        verify(hashOperations).put("reading-progress:pending:1:9", "percent", "55");
        verify(setOperations).add("reading-progress:dirty", "1:9");
    }

    @Test
    void recordHeartbeatDoesNotLowerPercent() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(hashOperations.get("reading-progress:pending:1:9", "percent")).thenReturn("80");

        buffer.recordHeartbeat(1L, 9L, 15, 55);

        verify(hashOperations, never()).put(eq("reading-progress:pending:1:9"), eq("percent"), any());
    }

    @Test
    void readPendingReturnsZeroesWhenNoBufferExists() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(hashOperations.get("reading-progress:pending:1:9", "seconds")).thenReturn(null);
        when(hashOperations.get("reading-progress:pending:1:9", "percent")).thenReturn(null);

        var snapshot = buffer.readPending(1L, 9L);

        assertThat(snapshot.seconds()).isZero();
        assertThat(snapshot.percent()).isZero();
    }

    @Test
    void dirtyTargetsParsesMembers() {
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.members("reading-progress:dirty")).thenReturn(Set.of("1:9"));

        var targets = buffer.dirtyTargets();

        assertThat(targets).containsExactly(new ReadingProgressBuffer.Target(1L, 9L));
    }

    @Test
    void dirtyTargetsReturnsEmptyWhenSetMissing() {
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.members("reading-progress:dirty")).thenReturn(null);

        assertThat(buffer.dirtyTargets()).isEmpty();
    }

    @Test
    void drainDecrementsByExactAmountAndRemovesFromDirtySet() {
        when(redisTemplate.opsForHash()).thenReturn(hashOperations);
        when(redisTemplate.opsForSet()).thenReturn(setOperations);
        when(hashOperations.get("reading-progress:pending:1:9", "seconds")).thenReturn("15");
        when(hashOperations.get("reading-progress:pending:1:9", "percent")).thenReturn("55");

        var snapshot = buffer.drain(new ReadingProgressBuffer.Target(1L, 9L));

        assertThat(snapshot.seconds()).isEqualTo(15);
        assertThat(snapshot.percent()).isEqualTo(55);
        verify(hashOperations).increment("reading-progress:pending:1:9", "seconds", -15L);
        verify(setOperations).remove("reading-progress:dirty", "1:9");
    }
}
