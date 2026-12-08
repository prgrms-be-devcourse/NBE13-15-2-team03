package com.kdt.reservation.room;

import com.kdt.reservation.reservation.ReservationStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room,Long> {

    /**
     * 한 숙소에 속한 "삭제되지 않은" 객실들을 번호(id) 순서대로 가져온다.
     *
     * [@Query 를 쓴 이유]
     * 엔티티 필드 이름에 밑줄(deleted_at)이 있어서 메서드 이름만으로는 조회문이 만들어지지 않는다.
     * 그래서 조회문(JPQL)을 직접 적었다. (AccommodationRepository 와 같은 이유)
     *
     * [조회문 읽는 법]
     * - select r from Room r                        : Room 엔티티를 r 이라는 별명으로 조회한다.
     * - where r.accommodation.id = :accommodationId : 이 숙소에 속한 객실만.
     * - and r.deleted_at is null                    : 삭제되지 않은 객실만. (soft delete)
     *     주의: "판매 중지(is_available = false)" 객실은 걸러 내지 않는다.
     *     이유: 명세 6.2 에서 판매 중지 객실도 상세 화면에는 보여 주기로 했기 때문이다.
     *           (예약만 막는다. 예약을 막는 일은 예약 API 쪽에서 한다.)
     * - order by r.id asc                           : 번호가 작은 것부터.
     *     이유: 정렬을 적지 않으면 조회할 때마다 순서가 달라질 수 있어 화면이 들쭉날쭉해진다.
     */
    @Query("select r from Room r where r.accommodation.id = :accommodationId and r.deleted_at is null order by r.id asc")
    List<Room> findActiveByAccommodationId(@Param("accommodationId") Long accommodationId);


    /**
     * [회원 탈퇴용 - A 임재상 추가] 이 호스트의 숙소에 속한 객실을 전부 soft delete (api-spec 5.4 HOST)
     * UserService.withdraw 에서 HOST 가 탈퇴할 때 호출한다
     * - 객실에는 주인(host_id) 칸이 없어서, 괄호 안에서 "이 호스트의 숙소 id 목록"을 먼저 구하고
     *   그 숙소들에 속한 객실을 삭제 표시한다
     * - @Modifying, updated_at 직접 기록 이유는 AccommodationRepository.softDeleteAllByHostId 와 같습니다
     * @return 값은 삭제 표시된 객실 개수가 보입니다
     */
    @Modifying
    @Query("""
            update Room r
            set r.deleted_at = :now, r.updated_at = :now
            where r.deleted_at is null
              and r.accommodation.id in (
                  select a.id from Accommodation a where a.user.id = :hostId
              )
            """)
    int softDeleteAllByHostId(@Param("hostId") Long hostId, @Param("now") LocalDateTime now);

    // 숙소별 삭제되지 않은 객실 수 (명세 7.1 roomCount). 각 행은 [숙소 id, 객실 수] 이고, 객실이 없는 숙소는 결과에 없다.
    @Query("""
            select r.accommodation.id, count(r) from Room r
            where r.accommodation.id in :accommodationIds
              and r.deleted_at is null
            group by r.accommodation.id
            """)
    List<Object[]> countActiveByAccommodationIds(@Param("accommodationIds") List<Long> accommodationIds);

    // 숙소를 삭제할 때 소속 객실도 함께 soft delete 한다 (명세 7.4). 이미 삭제된 객실은 건드리지 않는다.
    @Modifying
    @Query("""
            update Room r
            set r.deleted_at = :now, r.updated_at = :now
            where r.accommodation.id = :accommodationId
              and r.deleted_at is null
            """)
    int softDeleteAllByAccommodationId(@Param("accommodationId") Long accommodationId,
                                       @Param("now") LocalDateTime now);

    // 삭제되지 않은 객실 하나를 숙소와 함께 가져온다 (명세 8.2, 8.3). 숙소가 삭제된 객실은 찾지 않는다.
    @Query("""
            select r from Room r
            join fetch r.accommodation a
            where r.id = :roomId
              and r.deleted_at is null
              and a.deleted_at is null
            """)
    Optional<Room> findActiveById(@Param("roomId") Long roomId);

    // 객실 삭제 전 확인 (명세 8.3): 이 객실에 체크아웃 전인 예약이 있는지. 기준은 숙소 삭제(7.4)와 같다.
    @Query("""
            select count(r) > 0 from Reservation r
            where r.room.id = :roomId
              and r.status in :statuses
              and r.check_out_date >= :today
            """)
    boolean existsActiveReservation(@Param("roomId") Long roomId,
                                    @Param("statuses") List<ReservationStatus> statuses,
                                    @Param("today") LocalDate today);



    /**
     * [동시접속 차단 - 천승혁 추가] 이 객실을 조회하는 GUEST/HOST 구분없이 락 (api-spec 9.1)
     *
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Room> findWithLockById(Long id);
}
