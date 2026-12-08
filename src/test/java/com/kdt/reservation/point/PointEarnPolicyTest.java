package com.kdt.reservation.point;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

// PointEarnPolicy 테스트 (적립 시각 계산, 적립 가능 여부)
class PointEarnPolicyTest {

    private static final LocalDate CHECKOUT_DATE = LocalDate.of(2026, 12, 26);

    @Test
    @DisplayName("적립 시각은 체크아웃 다음날의 설정 시각(한국 시각)이다")
    void earnAt_nextDayAtEarnTime() {
        PointEarnPolicy policy = policy("11:00", "2026-12-04T03:00:00Z");

        assertThat(policy.earnAt(CHECKOUT_DATE)).isEqualTo(Instant.parse("2026-12-27T02:00:00Z"));
    }

    @Test
    @DisplayName("적립 시각 설정값을 바꾸면 그 시각으로 계산한다")
    void earnAt_followsConfiguredTime() {
        PointEarnPolicy policy = policy("09:30", "2026-12-04T03:00:00Z");

        assertThat(policy.earnAt(CHECKOUT_DATE)).isEqualTo(Instant.parse("2026-12-27T00:30:00Z"));
    }

    @ParameterizedTest(name = "지금이 {0}이면 {1}")
    @CsvSource({
            "2026-12-26T02:00:00Z, false",
            "2026-12-27T01:59:59Z, false",
            "2026-12-27T02:00:00Z, true",
            "2026-12-30T00:00:00Z, true"
    })
    @DisplayName("지금이 적립 시각 이후면(정각 포함) 적립할 수 있다")
    void isEarnable(String now, boolean expected) {
        PointEarnPolicy policy = policy("11:00", now);

        assertThat(policy.isEarnable(CHECKOUT_DATE)).isEqualTo(expected);
    }

    private PointEarnPolicy policy(String earnTime, String now) {
        return new PointEarnPolicy(earnTime, Clock.fixed(Instant.parse(now), ZoneId.of("Asia/Seoul")));
    }
}
