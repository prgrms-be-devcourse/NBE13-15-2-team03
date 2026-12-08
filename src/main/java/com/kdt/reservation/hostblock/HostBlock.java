package com.kdt.reservation.hostblock;

import com.kdt.reservation.user.Users;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 호스트가 게스트를 차단한 기록 (블랙리스트)
 * "누가(host) 누구를(guest) 막았다"를 한 줄씩 적는다. 호스트·게스트가 여러 명 ↔ 여러 명이라 테이블로 따로 둔다
 * 해제하면 행을 지운다
 */
@Entity
@Table(name = "host_block")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class HostBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", nullable = false)
    private Users host;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guest_id", nullable = false)
    private Users guest;

    @Column(name = "reason")
    private String reason;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime created_at;

    public static HostBlock create(Users host, Users guest, String reason) {
        HostBlock block = new HostBlock();
        block.host = host;
        block.guest = guest;
        block.reason = reason;
        return block;
    }
}