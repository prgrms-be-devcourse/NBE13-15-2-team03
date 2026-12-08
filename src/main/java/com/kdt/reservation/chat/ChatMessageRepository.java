package com.kdt.reservation.chat;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    // ---- 메시지 목록 (커서). 몇 개 가져올지는 Pageable 의 size 로 넘긴다 ----

    // 최신 N개 (방에 처음 들어갈 때). 최신순으로 꺼낸다
    @Query("select m from ChatMessage m where m.room.id = :roomId order by m.id desc")
    List<ChatMessage> findLatest(@Param("roomId") Long roomId, Pageable pageable);

    // before 보다 이전 N개 (위로 스크롤). 최신순으로 꺼낸다
    @Query("select m from ChatMessage m where m.room.id = :roomId and m.id < :before order by m.id desc")
    List<ChatMessage> findBefore(@Param("roomId") Long roomId, @Param("before") Long before, Pageable pageable);

    // after 보다 이후 N개 (새 메시지 확인). 오래된순으로 꺼낸다
    @Query("select m from ChatMessage m where m.room.id = :roomId and m.id > :after order by m.id asc")
    List<ChatMessage> findAfter(@Param("roomId") Long roomId, @Param("after") Long after, Pageable pageable);

    // 읽음 처리할 id 가 이 방의 메시지인지
    @Query("select count(m) > 0 from ChatMessage m where m.id = :messageId and m.room.id = :roomId")
    boolean existsInRoom(@Param("messageId") Long messageId, @Param("roomId") Long roomId);

    // ---- 안 읽은 수: 방 여러 개를 쿼리 한 번으로 (N+1 방지) ----
    // 각 줄 = [방 id, 안 읽은 수]. 안 읽은 게 0 인 방은 결과에 없다
    // 조건: 상대가 보낸 메시지 + 내 읽음 위치보다 뒤
    @Query("""
            select m.room.id, count(m)
            from ChatMessage m join m.room r
            where r.id in :roomIds
              and m.sender.id <> :userId
              and m.id > (case when r.guest.id = :userId then r.guest_last_read_id
                               else r.host_last_read_id end)
            group by m.room.id
            """)
    List<Object[]> countUnreadByRoomIds(@Param("roomIds") List<Long> roomIds, @Param("userId") Long userId);

    // 방 하나의 안 읽은 수 (내가 게스트인지 호스트인지에 따라 lastReadId 를 넘긴다)
    @Query("""
            select count(m) from ChatMessage m
            where m.room.id = :roomId and m.sender.id <> :userId and m.id > :lastReadId
            """)
    long countUnread(@Param("roomId") Long roomId, @Param("userId") Long userId, @Param("lastReadId") Long lastReadId);
}