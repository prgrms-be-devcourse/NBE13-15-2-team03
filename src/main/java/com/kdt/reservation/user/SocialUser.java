package com.kdt.reservation.user;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

@Entity
@Table(name = "social_user",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_social_user_provider",
                columnNames = {"provider","provider_user_id"})
)
@NoArgsConstructor
@EntityListeners(AuditingEntityListener.class)
@Getter
public class SocialUser {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id",nullable = false)
    private Users user;
    @Column(length = 20,nullable = false)
    private String provider;
    @Column(length = 255,nullable = false)
    private String provider_user_id;
    @CreatedDate
    @Column(name = "created_at",nullable = false)
    private LocalDateTime created_at;

    /**
     * 소셜 연결 생성. "이 회원 = 카카오의 몇 번 사용자"를 기록한다
     * provider 컬럼은 문자열이라 enum 이름("KAKAO")으로 넣는다
     */
    public static SocialUser create(Users user, Provider provider, String providerUserId) {
        SocialUser socialUser = new SocialUser();
        socialUser.user = user;
        socialUser.provider = provider.name();
        socialUser.provider_user_id = providerUserId;
        return socialUser;
    }
}
