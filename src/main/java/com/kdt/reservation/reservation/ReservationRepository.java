package com.kdt.reservation.reservation;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    @Query(value = """
            SELECT r
            FROM Reservation r JOIN FETCH r.room room JOIN FETCH r.user
            WHERE room.accommodation.id =:accommodationid
            AND (:roomid is null or room.id =:roomid)
            AND (:status is null or r.status =:status)
            ORDER BY r.check_in_date, r.id
            """,
        countQuery = """
            SELECT count(r) 
            FROM Reservation r
            WHERE r.room.accommodation.id =:accommodationid
            AND (:roomid is null or r.room.id =:roomid)
            AND (:status is null or r.status =:status)
            """
    )
    Page<Reservation> findReservationList(@Param("accommodationid") Long accommodationId,
                                          @Param("roomid") Long roomId,
                                          @Param("status")ReservationStatus status,
                                          Pageable pageable);

    @Query(value = "SELECT r FROM Reservation r JOIN FETCH r.room p JOIN FETCH p.accommodation " +
            "WHERE r.user.id =:userId " +
            "AND r.status = :status ORDER BY r.created_at DESC",
            countQuery = "SELECT count(r) FROM Reservation r WHERE r.user.id =:userId " +
                    "AND (:status is null or r.status = :status)")
    Page<Reservation> findAllByUserId(@Param("userId") Long userId,
                                      @Param("status") ReservationStatus status,
                                      Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Reservation> findWithLockById(Long id);

    // 같은 방에서 [checkIn, checkOut) 와 겹치는 진행 중 예약이 있는지
    // 겹침 조건: 기존.checkIn < 새.checkOut AND 기존.checkOut > 새.checkIn (퇴실일 = 다음 입실일은 겹침 아님)
    @Query("""
            select count(r) > 0 from Reservation r
            where r.room.id = :roomId
              and r.status in :statuses
              and r.check_in_date < :checkOut
              and r.check_out_date > :checkIn
            """)
    boolean existsOverlapping(@Param("roomId") Long roomId,
                              @Param("checkIn") LocalDate checkIn,
                              @Param("checkOut") LocalDate checkOut,
                              @Param("statuses") List<ReservationStatus> statuses);

    //6.3
    @Query("""
            SELECT r
            FROM Reservation r 
            WHERE r.room.accommodation.id=:accommodationId
            AND r.check_out_date > :from
            AND r.check_in_date <= :to
            AND r.cancelled_at is null
            AND r.status IN :statuses
            ORDER BY r.check_in_date,r.id
            """)
    List<Reservation> findByAccommodationId(@Param("accommodationId")Long accommodationId,
                                            @Param("from")LocalDate from,
                                            @Param("to")LocalDate to,
                                            @Param("statuses") List<ReservationStatus> statuses);


    /**
     * [회원 탈퇴용 - A 임재상 추가] 이 회원이 예약자인 예약 중, 체크아웃 전이고 진행 중인 게 있는지 (api-spec 5.4 GUEST)
     * UserService.withdraw 에서 탈퇴 가능 여부를 확인할 때 호출한다
     * <p>
     * - r.status in :statuses       : 예약 상태가 목록(PENDING, CONFIRMED) 중 하나
     * - r.check_out_date >= :today  : 체크아웃 날짜가 오늘이거나 이후 (당일은 아직 묵는 중일 수 있어서 포함)
     * - count(r) > 0                : 하나라도 있으면 true
     *
     * @param statuses 진행 중으로 볼 예약 상태 목록 (서비스에서 PENDING, CONFIRMED 를 넘김)
     * @return 진행 중인 예약이 있으면 true
     */
    @Query("""
            select count(r) > 0 from Reservation r
            where r.user.id = :userId
              and r.status in :statuses
              and r.check_out_date >= :today
            """)
    boolean existsActiveByGuestId(@Param("userId") Long userId,
                                  @Param("statuses") List<ReservationStatus> statuses,
                                  @Param("today") LocalDate today);

    /**
     * [회원 탈퇴용 - A 임재상 추가] 이 회원이 주인인 숙소의 객실에 걸린 예약 중, 체크아웃 전이고 진행 중인 게 있는지 (api-spec 5.4 HOST)
     * UserService.withdraw 에서 탈퇴 가능 여부를 확인할 때 호출한다
     * <p>
     * - r.room.accommodation.user.id : 예약 → 객실 → 숙소 → 숙소 주인 순서로 따라간다
     * - 상태·날짜 조건은 existsActiveByGuestId 와 같다
     *
     * @param statuses 진행 중으로 볼 예약 상태 목록 (서비스에서 PENDING, CONFIRMED 를 넘김)
     * @return 진행 중인 예약이 있으면 true
     */
    @Query("""
            select count(r) > 0 from Reservation r
            where r.room.accommodation.user.id = :hostId
              and r.status in :statuses
              and r.check_out_date >= :today
            """)
    boolean existsActiveByHostId(@Param("hostId") Long hostId,
                                 @Param("statuses") List<ReservationStatus> statuses,
                                 @Param("today") LocalDate today);

    /**
     * [호스트 차단용 - A 임재상 추가] 이 게스트가 이 호스트의 숙소를 예약한 적이 있는지 (상태 무관)
     * 호스트가 아무 회원 번호나 넣어서 차단하는 걸 막으려고, 내 숙소 손님만 차단할 수 있게 확인한다
     */
    @Query("""
            select count(r) > 0 from Reservation r
            where r.room.accommodation.user.id = :hostId
              and r.user.id = :guestId
            """)
    boolean existsByHostIdAndGuestId(@Param("hostId") Long hostId, @Param("guestId") Long guestId);

    // 기준 시각 이전에 생성된 PENDING 예약의 ID를 조회한다
    @Query("""
            select r.id from Reservation r
            where r.status = com.kdt.reservation.reservation.ReservationStatus.PENDING
            and r.created_at < :threshold
            """)
    List<Long> findExpiredPendingIds(@Param("threshold") LocalDateTime threshold);

    // 체크아웃이 지났고 적립 내역이 없는 CONFIRMED 예약을 조회한다
    @Query("""
            select r from Reservation r
            where r.status = com.kdt.reservation.reservation.ReservationStatus.CONFIRMED
            and r.check_out_date < :today
            and not exists (
                        select 1 from PointHistory ph
                        where ph.reservation = r
                        and ph.pointType = com.kdt.reservation.point.PointType.EARN
                        )
            """)
    List<Reservation> findPointEarnTargets(@Param("today") LocalDate today);
}
