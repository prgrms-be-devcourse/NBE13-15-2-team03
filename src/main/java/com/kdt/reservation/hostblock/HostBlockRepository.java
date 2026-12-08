package com.kdt.reservation.hostblock;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface HostBlockRepository extends JpaRepository<HostBlock, Long> {

    /** 이 호스트가 이 게스트를 차단했는지 (예약 생성, 중복 차단 확인) */
    @Query("""
            select count(b) > 0 from HostBlock b
            where b.host.id = :hostId and b.guest.id = :guestId
            """)
    boolean existsByHostIdAndGuestId(@Param("hostId") Long hostId, @Param("guestId") Long guestId);

    /** 해제할 차단 한 줄 */
    @Query("""
            select b from HostBlock b
            where b.host.id = :hostId and b.guest.id = :guestId
            """)
    Optional<HostBlock> findByHostIdAndGuestId(@Param("hostId") Long hostId, @Param("guestId") Long guestId);

    /**
     * 내 차단 목록 (최신순). 게스트 닉네임을 같이 보여 주려고 게스트까지 한 번에 가져온다
     * countQuery: 페이지 계산용 개수 쿼리. join fetch 가 있으면 따로 적어야 한다
     */
    @Query(value = """
            select b from HostBlock b
            join fetch b.guest
            where b.host.id = :hostId
            order by b.created_at desc, b.id desc
            """,
            countQuery = """
            select count(b) from HostBlock b
            where b.host.id = :hostId
            """)
    Page<HostBlock> findAllByHostId(@Param("hostId") Long hostId, Pageable pageable);

    // 이 게스트를 차단한 호스트 id 들 (hostIds 중에서)
    @Query("select b.host.id from HostBlock b where b.guest.id = :guestId and b.host.id in :hostIds")
    List<Long> findBlockingHostIds(@Param("guestId") Long guestId, @Param("hostIds") Collection<Long> hostIds);
}