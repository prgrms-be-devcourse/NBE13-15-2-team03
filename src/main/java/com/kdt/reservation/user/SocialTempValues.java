package com.kdt.reservation.user;

import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 소셜 가입 회원의 임시 값 규칙 (api-spec 0-1 4번)
 *
 * 소셜 로그인은 전화번호·생년월일을 주지 않는데, DB 컬럼은 NOT NULL 이라 임시 값을 넣는다.
 * 만드는 곳(SocialAccountService)과 판단하는 곳(GetUserResponse, AuthService)이 같은 규칙을 쓰도록 여기 모은다.
 */
public final class SocialTempValues {

    // 임시 전화번호는 "S" + 숫자 19자리 (총 20자 = phone 컬럼 최대 길이)
    // 진짜 번호는 숫자만 10~11자리라 "S" 로 시작하면 절대 겹치지 않는다
    public static final String TEMP_PHONE_PREFIX = "S";

    public static final LocalDate TEMP_BIRTH_DATE = LocalDate.of(1900, 1, 1);

    private SocialTempValues() {
        // 상수·static 메서드만 있는 클래스라 객체를 못 만들게 막음
    }

    /** 새 임시 전화번호. 0 ~ Long 최대값 중 무작위 숫자를 19자리로 맞춤 (앞자리는 0 으로 채움) */
    public static String newTempPhone() {
        long random = ThreadLocalRandom.current().nextLong(Long.MAX_VALUE);
        return TEMP_PHONE_PREFIX + String.format("%019d", random);
    }

    public static boolean isTempPhone(String phone) {
        return phone != null && phone.startsWith(TEMP_PHONE_PREFIX);
    }

    public static boolean isTempBirthDate(LocalDate birthDate) {
        return TEMP_BIRTH_DATE.equals(birthDate);
    }
}