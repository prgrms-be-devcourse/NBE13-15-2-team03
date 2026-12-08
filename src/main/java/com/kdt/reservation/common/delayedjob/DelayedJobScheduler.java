package com.kdt.reservation.common.delayedjob;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;

//역할 ) schedule(종류, 대상ID, 실행시각),cancel(종류, 대상ID)(Redis 쓰기)
@Component
@RequiredArgsConstructor
public class DelayedJobScheduler {

    private static final String KEY_PREFIX="reservation:delayed-job:";
    private final DelayedJobWorker worker;

    //변수 선언, 어노테이션으로 주입
    private final StringRedisTemplate redisTemplate;

    //스케줄 삽입
    //파라미터가 Instant인 이유: TaskScheduler.schedule이 Instant를 받고 시간대 변환 실수가 없다.
    public void schedule(JobType type, Long targetId, Instant runAt){
        //키: KEY_PREFIX+종류
        //값: targetId를 문자열로
        //점수: runAt의 epoch 밀리초
        //-> redisTemplate.opsForZSet().add(키,값,점수)
        String key = key(type);
        String value = String.valueOf(targetId);
        Long score = runAt.toEpochMilli();
        redisTemplate.opsForZSet().add(key,value,score);
        worker.onJobScheduled(runAt);
    }
    public void cancel(JobType type,Long targetId){
        redisTemplate.opsForZSet().remove(key(type),String.valueOf(targetId));
    }
    private String key(JobType type){
        return KEY_PREFIX+type;
    }

}
