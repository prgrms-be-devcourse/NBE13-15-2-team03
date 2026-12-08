package com.kdt.reservation.chat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {

    // 이 숙소에 이 게스트의 방이 있나 (대화방 열기: 있으면 그 방)
    @Query("select r from ChatRoom r where r.accommodation.id = :accommodationId and r.guest.id = :guestId")
    Optional<ChatRoom> findByAccommodationAndGuest(@Param("accommodationId") Long accommodationId,
                                                   @Param("guestId") Long guestId);

    // 방 하나 + 숙소·게스트·호스트를 한 번에 (권한 확인, canSend 판단에 다 필요해서)
    @Query("""
            select r from ChatRoom r
            join fetch r.accommodation
            join fetch r.guest
            join fetch r.host
            where r.id = :roomId
            """)
    Optional<ChatRoom> findWithMembersById(@Param("roomId") Long roomId);

    // 게스트의 방 목록 / 호스트의 방 목록 (메시지 있는 방만, 최근 대화순)
    // "guest_id = ? or host_id = ?" 하나로 합치지 않고 둘로 나눈 이유:
    // OR 로 묶으면 인덱스 하나로 못 찾아서 느려질 수 있다. 역할(GUEST/HOST)을 알면 쓸 인덱스가 정해진다
    @Query(value = """
            select r from ChatRoom r
            join fetch r.accommodation
            join fetch r.host
            where r.guest.id = :userId and r.last_message_at is not null
            order by r.last_message_at desc, r.id desc
            """,
            countQuery = "select count(r) from ChatRoom r where r.guest.id = :userId and r.last_message_at is not null")
    Page<ChatRoom> findGuestRooms(@Param("userId") Long userId, Pageable pageable);

    @Query(value = """
            select r from ChatRoom r
            join fetch r.accommodation
            join fetch r.guest
            where r.host.id = :userId and r.last_message_at is not null
            order by r.last_message_at desc, r.id desc
            """,
            countQuery = "select count(r) from ChatRoom r where r.host.id = :userId and r.last_message_at is not null")
    Page<ChatRoom> findHostRooms(@Param("userId") Long userId, Pageable pageable);

    // ---- 값 바꾸기: 엔티티 변경 감지 대신 필요한 칸만 UPDATE (갱신 손실 방지) ----

    // 메시지를 보내면 방의 마지막 메시지·시각을 바꾼다
    @Modifying
    @Query("""
            update ChatRoom r
            set r.last_message_content = :preview, r.last_message_at = :sentAt
            where r.id = :roomId
            """)
    void updateLastMessage(@Param("roomId") Long roomId,
                           @Param("preview") String preview,
                           @Param("sentAt") LocalDateTime sentAt);

    // 읽음 위치는 "지금보다 클 때만" 바꾼다. 비교와 변경을 DB 가 한 번에 해서 동시 요청에도 안전하다
    // 돌려주는 숫자 = 바뀐 줄 수 (0 이면 이미 더 뒤까지 읽은 상태)
    @Modifying
    @Query("""
            update ChatRoom r set r.guest_last_read_id = :messageId
            where r.id = :roomId and r.guest_last_read_id < :messageId
            """)
    int updateGuestLastRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);

    @Modifying
    @Query("""
            update ChatRoom r set r.host_last_read_id = :messageId
            where r.id = :roomId and r.host_last_read_id < :messageId
            """)
    int updateHostLastRead(@Param("roomId") Long roomId, @Param("messageId") Long messageId);
}