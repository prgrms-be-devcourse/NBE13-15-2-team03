package com.kdt.reservation.common.delayedjob;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;

import java.time.Instant;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
public class DelayedJobSchedulerTest {

    private static final String KEY = "reservation:delayed-job:RESERVATION_EXPIRE";
    private static final Long NOW = 1_700_000_000_000L;
    //가짜 redis 도구
    @Mock
    private StringRedisTemplate redisTemplate;
    //ZSet용 가짜 메뉴
    @Mock
    private ZSetOperations<String,String>zSetOperations;
    @Mock
    private DelayedJobScheduler scheduler;
    @Mock
    DelayedJobWorker worker;

    @BeforeEach
    void setUp(){
        scheduler=new DelayedJobScheduler(worker, redisTemplate);
    }

    @Test
    public void schedul_test(){
        // given: redisTemplate.opsForZSet() 이 zSetOperations 를 돌려주도록
        given(redisTemplate.opsForZSet()).willReturn(zSetOperations);

        // when : scheduler.schedule(종류, 501L, Instant.ofEpochMilli(...))
        scheduler.schedule(JobType.RESERVATION_EXPIRE,501L, Instant.ofEpochMilli(1_700_000_000_000L));
        // then : verify(zSetOperations).add(KEY, "501", 점수(double))
        verify(zSetOperations).add(KEY,"501",NOW);
    }
    @Test
    void cancel(){
        // given / when / then: verify(zSetOperations).remove(KEY, "501")
        given(redisTemplate.opsForZSet()).willReturn(zSetOperations);
        scheduler.cancel(JobType.RESERVATION_EXPIRE,501L);
        verify(zSetOperations).remove(KEY,"501");
    }



}
