package com.kdt.reservation.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration
@EnableScheduling
public class SchedulingConfig {
    @Bean
    public TaskScheduler taskScheduler(){
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        //스레드 사이즈
        // 1 넣으면 한번에 하나씩만 실행, 느린 핸들러인 경우 다른 알람을 막는다..
        // 2 넣으면 느린핸들러가 있어도 알람이 울리지만 run()이 동시에 두번 실행될 수 있어서 worker에서 싱크로 작업이 필요..
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("delayed-job-");
        return scheduler;
    }

}
