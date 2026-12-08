package com.kdt.reservation.chat;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.user.Users;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;

/**
 * 숙소 문의 대화방. 숙소 1개 + 게스트 1명 = 방 1개 (uk_chat_room)
 * 값은 엔티티로 바꾸지 않고 ChatRoomRepository 의 UPDATE 쿼리로만 바꾼다 (갱신 손실 방지)
 */
@Entity
@Table(name = "chat_room")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
public class ChatRoom {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "accommodation_id", nullable = false)
    private Accommodation accommodation;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "guest_id", nullable = false)
    private Users guest;

    // 숙소에서도 찾을 수 있지만, 방 목록을 호스트 기준으로 바로 조회하려고 같이 저장한다
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "host_id", nullable = false)
    private Users host;

    // 마지막으로 읽은 메시지 id. 0 = 아직 아무것도 안 읽음
    @Column(name = "guest_last_read_id", nullable = false)
    private Long guest_last_read_id = 0L;

    @Column(name = "host_last_read_id", nullable = false)
    private Long host_last_read_id = 0L;

    // 방 목록 미리보기·정렬용 (반정규화). null = 아직 메시지 없음 → 목록에 안 나옴
    @Column(name = "last_message_content", length = 50)
    private String last_message_content;

    @Column(name = "last_message_at")
    private LocalDateTime last_message_at;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime created_at;

    public static ChatRoom create(Accommodation accommodation, Users guest) {
        ChatRoom room = new ChatRoom();
        room.accommodation = accommodation;
        room.guest = guest;
        room.host = accommodation.getUser();
        return room;
    }

    public boolean isGuest(Long userId) {
        return guest.getId().equals(userId);
    }

    public boolean isHost(Long userId) {
        return host.getId().equals(userId);
    }

    // 나(userId) 기준 상대방
    public Users counterpartOf(Long userId) {
        return isGuest(userId) ? host : guest;
    }

    // 나(userId)가 마지막으로 읽은 메시지 id
    public Long lastReadIdOf(Long userId) {
        return isGuest(userId) ? guest_last_read_id : host_last_read_id;
    }

    // 상대방이 마지막으로 읽은 메시지 id
    public Long counterpartLastReadIdOf(Long userId) {
        return isGuest(userId) ? host_last_read_id : guest_last_read_id;
    }
}