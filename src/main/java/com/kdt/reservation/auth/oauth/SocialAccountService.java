package com.kdt.reservation.auth.oauth;

import com.kdt.reservation.point.PointService;
import com.kdt.reservation.user.Role;
import com.kdt.reservation.user.SocialTempValues;
import com.kdt.reservation.user.SocialUser;
import com.kdt.reservation.user.SocialUserRepository;
import com.kdt.reservation.user.UserRepository;
import com.kdt.reservation.user.Users;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 소셜 계정으로 우리 회원을 찾거나 만든다 (api-spec 4.2)
 */
@Service
@RequiredArgsConstructor
public class SocialAccountService {

    private static final String DEFAULT_NICKNAME = "소셜회원";
    private static final int NICKNAME_MAX_LENGTH = 20;       // users.nickname 컬럼 길이
    private static final int TEMP_PHONE_MAX_TRIES = 5;

    private final SocialUserRepository socialUserRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PointService pointService;

    /**
     * 결과. 엔티티 대신 필요한 값만 담아서 돌려준다
     * (트랜잭션 밖에서 엔티티를 만지면 지연 로딩 에러가 날 수 있어서)
     */
    public record Result(Long userId, Role role, boolean newUser) {
    }

    @Transactional
    public Result findOrCreate(OAuth2UserInfo info) {
        // 1. 이미 연결된 소셜 계정이면 그 회원으로 로그인
        Optional<SocialUser> linked = socialUserRepository
                .findByProviderAndProviderUserId(info.provider().name(), info.providerUserId());

        if (linked.isPresent()) {
            Users user = linked.get().getUser();
            // 탈퇴한 회원: 같은 소셜 계정으로 다시 가입도 못 함 (login_id 가 이미 있어서). 로그인 실패 처리
            if (user.isDeleted()) {
                throw new OAuth2AuthenticationException(new OAuth2Error("withdrawn_user"), "탈퇴한 계정입니다.");
            }
            return new Result(user.getId(), user.getRole(), false);
        }

        // 2. 처음이면 회원 + 소셜 연결 + 포인트 생성 (api-spec 0-1 4번 임시 값)
        Users user = Users.createSocial(
                info.provider().name().toLowerCase() + "_" + info.providerUserId(),   // kakao_1234567890
                passwordEncoder.encode(UUID.randomUUID().toString()),                 // 아무도 모르는 비밀번호
                normalizeNickname(info.nickname()),
                newUniqueTempPhone(),
                SocialTempValues.TEMP_BIRTH_DATE);

        Users saved = userRepository.save(user);
        socialUserRepository.save(SocialUser.create(saved, info.provider(), info.providerUserId()));
        pointService.createDefault(saved);   // 일반 가입과 같게 포인트 행 생성 (명세: 가입 시 만든다)

        return new Result(saved.getId(), saved.getRole(), true);
    }

    /** 닉네임이 없으면 기본값, 길면 20자로 자름 (DB 컬럼 길이) */
    private String normalizeNickname(String nickname) {
        if (nickname == null || nickname.isBlank()) {
            return DEFAULT_NICKNAME;
        }
        String trimmed = nickname.trim();
        return trimmed.length() > NICKNAME_MAX_LENGTH ? trimmed.substring(0, NICKNAME_MAX_LENGTH) : trimmed;
    }

    /**
     * 겹치지 않는 임시 전화번호. 무작위 19자리라 겹칠 일이 사실상 없지만,
     * phone 은 UNIQUE 라 혹시 몰라 확인하고 겹치면 다시 뽑는다
     */
    private String newUniqueTempPhone() {
        for (int i = 0; i < TEMP_PHONE_MAX_TRIES; i++) {
            String phone = SocialTempValues.newTempPhone();
            if (!userRepository.existsByPhone(phone)) {
                return phone;
            }
        }
        throw new IllegalStateException("임시 전화번호 생성에 실패했습니다.");
    }
}