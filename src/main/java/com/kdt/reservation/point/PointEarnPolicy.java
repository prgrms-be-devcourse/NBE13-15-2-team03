package com.kdt.reservation.point;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;

// 포인트 적립 시각을 계산하고 적립할 수 있는 시점인지 판단한다
@Component
public class PointEarnPolicy {
    private final LocalTime earnTime;
    private final Clock clock;

    @Autowired
    public PointEarnPolicy(@Value("${kdt.delayed-job.point-earn-time:11:00}") String earnTime, Clock clock) {
        this.earnTime = LocalTime.parse(earnTime);
        this.clock = clock;
    }

    // 체크아웃 다음날의 적립 시각을 구한다
    public Instant earnAt(LocalDate checkoutDate) {
        return checkoutDate.plusDays(1)
                .atTime(this.earnTime)
                .atZone(this.clock.getZone())
                .toInstant();
    }

    // 지금이 적립 시각 이후인지 확인한다
    public boolean isEarnable(LocalDate checkoutDate) {
        return !Instant.now(this.clock).isBefore(this.earnAt(checkoutDate));
    }
}
