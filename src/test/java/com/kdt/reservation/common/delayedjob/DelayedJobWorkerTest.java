package com.kdt.reservation.common.delayedjob;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.TaskScheduler;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class DelayedJobWorkerTest {

    private static final String KEY = "reservation:delayed-job:RESERVATION_EXPIRE";
    private static final long NOW = 1_700_000_000_000L;

    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private ZSetOperations<String, String> zSetOperations;
    @Mock
    private TaskScheduler taskScheduler;
    @Mock
    private DelayedJobHandler handler;

    // 테스트 대상이라 mock이 아닌 진짜 객체
    private DelayedJobWorker worker;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.ofEpochMilli(NOW), ZoneId.of("Asia/Seoul"));
        worker = new DelayedJobWorker(redisTemplate, taskScheduler, clock, List.of(handler));
    }

    @Test
    @DisplayName("시각이 지난 작업은 핸들러가 처리하고 Redis에서 지운다")
    void processDueJobs_success() throws Exception {
        // given
        given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
        // 다른 JobType 키 조회는 빈 결과 (먼저 선언해야 아래 구체적인 스터빙이 우선 적용됨)
        given(zSetOperations.rangeByScore(anyString(), anyDouble(), anyDouble()))
                .willReturn(Set.of());
        given(zSetOperations.rangeByScore(KEY, Double.NEGATIVE_INFINITY, NOW))
                .willReturn(Set.of("501"));
        given(handler.type()).willReturn(JobType.RESERVATION_EXPIRE);

        // when
        worker.processDueJobs();

        // then
        verify(handler).handle(501L);
        verify(zSetOperations).remove(KEY, "501");
    }
}
