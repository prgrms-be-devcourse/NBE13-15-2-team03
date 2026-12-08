package com.kdt.reservation.user;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 소셜 임시 값 규칙 테스트 (api-spec 0-1 4번)
 */
class SocialTempValuesTest {

    @Test
    @DisplayName("임시 전화번호는 S + 숫자 19자리, 총 20자 (phone 컬럼 최대 길이)")
    void tempPhone_format() {
        String phone = SocialTempValues.newTempPhone();

        assertThat(phone).hasSize(20);
        assertThat(phone).matches("^S\\d{19}$");
    }

    @Test
    @DisplayName("임시 전화번호는 만들 때마다 다르다")
    void tempPhone_unique() {
        assertThat(SocialTempValues.newTempPhone()).isNotEqualTo(SocialTempValues.newTempPhone());
    }

    @Test
    @DisplayName("임시 전화번호만 임시 값으로 판단하고, 진짜 번호와 null 은 아니다")
    void isTempPhone() {
        assertThat(SocialTempValues.isTempPhone(SocialTempValues.newTempPhone())).isTrue();
        assertThat(SocialTempValues.isTempPhone("01012345678")).isFalse();
        assertThat(SocialTempValues.isTempPhone(null)).isFalse();
    }

    @Test
    @DisplayName("1900-01-01 만 임시 생년월일로 판단한다")
    void isTempBirthDate() {
        assertThat(SocialTempValues.isTempBirthDate(LocalDate.of(1900, 1, 1))).isTrue();
        assertThat(SocialTempValues.isTempBirthDate(LocalDate.of(1998, 5, 17))).isFalse();
    }
}