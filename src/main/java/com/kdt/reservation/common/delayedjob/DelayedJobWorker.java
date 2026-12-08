package com.kdt.reservation.common.delayedjob;

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;

//역할 ) 타이머관리 + 실행
//워커가 하는일
//아까 만든 DelayedJobScheduler 보면 예약? 그 score로 우선순위를 설정하고 해당하는 reservationid를 키로 넣는 과정과 cancel을 통해 내리는 과정이 있다
//이거는 워커가 없으면 직접 호출할때만 schedule 되거나 cancel되기에 일반 메서드랑 같게 동작한다
//워커를 통해 가장 빠른 작업시각을 알아내 시간을 맞춰 그 시각이 지나면 핸들러에 넘기고 끝나면 다시 가장 빠른 작업을 알아내 시간을 맞춘다

@Component
@RequiredArgsConstructor
public class DelayedJobWorker {
    //redis도구
    private final StringRedisTemplate redisTemplate;
    //알람도구
    private final TaskScheduler taskScheduler;
    //시계
    private final Clock clock;
    //핸들러모음
    private final List<DelayedJobHandler> handlers;
    //현재 알람 예약증
    private ScheduledFuture<?> scheduledFuture;
    //현재 맞춰둔 알람 시각(알람이 없으면 null)
    private Instant scheduledAt;
    //재시도 간격
    //임의로 30초 설정하였습니다
    private final Duration retryDelay = Duration.ofSeconds(30);

    //시작할때 resetTimer를 한번 호출시켜 가장 우선순위 시각을 구하는 코드
    @EventListener(ApplicationReadyEvent.class)
    public void start(){
        resetTimer();
    }
    //retryDelay가 있지만 혹시 모르는 상황에따라1분마다 resetTimer()를 작동시키는 방어코드
    @Scheduled(fixedDelay = 60_000)
    public void periodCheck(){
        resetTimer();
    }

    //스케줄러에서 부를때 사용되는 메서드
    public synchronized  void onJobScheduled(Instant runAt){
        if(scheduledAt == null || runAt.isBefore(scheduledAt))
            resetTimer();
    }

    //순서
    //resetTimer->run->processDueJobs

    //synchronized를 사용하여 이 메서드를 한번에 한 스레드만 실행하게,
    // 등록요청 스레드와 알림 스레드가 동시에 건드리는것을 방지
    private synchronized void resetTimer(){
        //1. 가장 빠른 작업 구하기
        Instant earliest = findEarliestRunAt();
        //2.기존 알림이 있으면 취소
        if(scheduledFuture != null)
            //false는 "이미 실행중인 작업은 건드리지 않겠다"라는 뜻
            scheduledFuture.cancel(false);
        //3. 작업이 없으면
        if(earliest ==null){
            scheduledFuture = null;
            scheduledAt = null;
            return;
        }
        //작업이 있으면
        scheduledFuture = taskScheduler.schedule(()->run(),earliest);
        scheduledAt = earliest;

    }

    //알람이 울렸을때 시각이 지난 작업들을 찾아서 핸들러에 넘기고 성공하면 지우고 끝나면 알람을 다시 맞추는 메서드
    private void run(){
        try{
            processDueJobs();
        }
        finally{
            resetTimer();
        }
    }

    //테스트를 위해 private 접근 제어자 삭제
    void processDueJobs(){
        long nowMillis = Instant.now(this.clock).toEpochMilli();
        for(JobType type:JobType.values()){
            String key = makeKey(type);
            //해야할 작업들의 set, id로만 들어간다..
            //ZRANGEBYSCORE 키 -inf 2000 명령어와 같은 코드, NEGATIVE_INFINITY 가 -inf에 대응 (0~무한 까지)(전체),
            // nowMillis이전까지의 score.toEpochMilli만
            Set<String> dueIds = redisTemplate.opsForZSet()
                    .rangeByScore(key,Double.NEGATIVE_INFINITY,nowMillis);

            //nowMillies보다 작은 score.toEpochMilli()가 없는경우
            if(dueIds == null || dueIds.isEmpty())
                continue;
            //핸들러 호출 / 성공시 제거/실패시 재등록
            for(String id: dueIds){
                try{
                    DelayedJobHandler handler = findHandler(type);
                    handler.handle(Long.valueOf(id));
                    redisTemplate.opsForZSet().remove(key,id);
                }//실패시 재등록
                catch (Exception e){
                    rescheduleLater(key,id);
                }

            }

        }
    }

    //가장 빠른 작업 찾기
    //찾아서 runAt(millisec로 바꾼 score)값을 돌려줍니다
    private Instant findEarliestRunAt(){
        Instant earliest = null;
        for(JobType type : JobType.values()){
            String key = makeKey(type);
            //ZRANGE 키 0 0 WITHSCORES
            //ZRANGE reservation:delayed-job:RESERVATION_EXPIRE 0 0 WITHSCORES 이거와 같은 명령
            //선두를 가져옵니다
            Set<ZSetOperations.TypedTuple<String>> result = redisTemplate.opsForZSet().rangeWithScores(key,0,0);
            //redis가 비어있는 배열일 경우(키가 없는 경우, 작업이 없는 경우)
            if(result == null || result.isEmpty()){
                continue;
            }
            //result에서 첫번째 항목을 꺼내는 코드, ZRANGE 했을때 나오는 결과들 중에서 첫번째 결과 (작업ID와 해당 SCORE)
            ZSetOperations.TypedTuple<String> first = result.iterator().next();
            //한쌍(작업아이디와 score)에서 점수만 꺼냅니다
            Double score = first.getScore();
            //점수를 시각으로 바꿔서 돌려줍니다.
            Instant runAt = Instant.ofEpochMilli(score.longValue());
            if(earliest == null || runAt.isBefore(earliest))
                earliest = runAt;
        }
        return earliest;
    }


    private DelayedJobHandler findHandler(JobType type){
        for(DelayedJobHandler h:handlers){
            if(h.type() == type)
                return h;
        }
        throw new BusinessException(ErrorCode.DELAYED_JOB_HANDLER_NOT_FOUND);
    }

    //JobType(ENUM)에 맞춰서 키를 생성합니다
    private String makeKey(JobType type){
            String key = "reservation:delayed-job:"+type;
            return key;
    }
    private void rescheduleLater(String key, String id){
        Long retryAt = Instant.now(this.clock).plus(retryDelay).toEpochMilli();
        redisTemplate.opsForZSet().add(key,id,retryAt);
    }

}
