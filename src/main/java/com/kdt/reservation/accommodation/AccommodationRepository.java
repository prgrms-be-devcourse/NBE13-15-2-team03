package com.kdt.reservation.accommodation;

import com.kdt.reservation.reservation.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AccommodationRepository extends JpaRepository<Accommodation, Long> {

    @Query("""
            select count(a) > 0 from Accommodation a
            where a.id = :id
              and a.deleted_at is null
            """)
    boolean existsActiveById(@Param("id") Long id);

    /**
     * 삭제되지 않은 숙소 한 건을 번호(id)로 찾는다. 숙소 주인(host) 정보도 함께 가져온다.
     *
     * [@Query 를 쓴 이유]
     * 원래는 메서드 "이름"만 규칙대로 지어도 스프링이 조회문을 만들어 준다.
     * 그런데 우리 엔티티의 필드 이름이 deleted_at 처럼 밑줄(_)을 포함하고 있어서,
     * 스프링이 밑줄을 "하위 객체로 들어가라"는 뜻으로 잘못 해석해 앱이 켜지지 않는다. (PR #34 에서 공유된 문제)
     * 그래서 조회문(JPQL)을 직접 적었다.
     *
     * [조회문 읽는 법] JPQL 은 DB 테이블이 아니라 "엔티티 클래스 이름과 필드 이름"으로 쓴다.
     * - select a from Accommodation a : Accommodation 엔티티를 a 라는 별명으로 조회한다.
     * - join fetch a.user             : 숙소 주인(Users)도 같은 조회에서 한 번에 가져온다.
     *     이유: Accommodation.user 는 LAZY(필요해질 때 따로 조회) 설정이다. 이렇게 하지 않으면
     *           주인 닉네임을 꺼내는 순간 DB 조회가 한 번 더 나간다.
     *           응답에 주인 정보가 항상 들어가므로 처음부터 한 번에 가져오는 편이 낫다.
     * - where a.id = :id              : 번호가 일치하는 숙소만. (:id 자리에 아래 @Param("id") 값이 들어간다)
     * - and a.deleted_at is null      : 삭제 시각이 비어 있는(= 삭제되지 않은) 숙소만.
     *     이유: 우리 서비스는 삭제할 때 행을 지우지 않고 deleted_at 에 시각만 적는다(soft delete).
     *           그래서 조회할 때 "삭제되지 않은 것만"이라는 조건을 직접 붙여야 한다. (명세 6.2: 삭제된 숙소는 404)
     *
     * [반환 타입이 Optional 인 이유]
     * 찾는 숙소가 없을 수도 있다. Optional 은 "값이 있을 수도, 없을 수도 있는 상자"다.
     * 이 상자로 돌려주면 호출한 쪽(서비스)이 "없을 때 어떻게 할지"를 빠뜨리지 않고 처리하게 된다.
     */
    @Query("select a from Accommodation a join fetch a.user where a.id = :id and a.deleted_at is null")
    Optional<Accommodation> findActiveById(@Param("id") Long id);


    /**
     * [회원 탈퇴용 - A 임재상 추가] 이 호스트의 숙소를 전부 soft delete (api-spec 5.4 HOST)
     * UserService.withdraw 에서 HOST 가 탈퇴할 때 호출한다
     * - UPDATE 한 번으로 여러 숙소를 처리한다 (하나씩 꺼내서 바꾸면 숙소 개수만큼 쿼리가 나감)
     * - @Modifying: 조회가 아니라 데이터를 바꾸는 쿼리라는 표시. UPDATE/DELETE @Query 에는 필수
     * - DB 를 직접 UPDATE 해서 @LastModifiedDate 가 동작하지 않으므로 updated_at 도 쿼리에서 직접 기록한다
     * @return 삭제 표시된 숙소 개수값이 보입니다
     */
    @Modifying
    @Query("""
            update Accommodation a
            set a.deleted_at = :now, a.updated_at = :now
            where a.user.id = :hostId
              and a.deleted_at is null
            """)
    int softDeleteAllByHostId(@Param("hostId") Long hostId, @Param("now") LocalDateTime now);

    // 내 숙소 목록 (명세 7.1): 이 호스트가 등록한 삭제되지 않은 숙소를 최신순으로 조회한다.
    @Query(value = """
            select a from Accommodation a
            where a.user.id = :hostId
              and a.deleted_at is null
            order by a.created_at desc, a.id desc
            """,
            countQuery = """
                    select count(a) from Accommodation a
                    where a.user.id = :hostId
                      and a.deleted_at is null
                    """)
    Page<Accommodation> findActiveByHostId(@Param("hostId") Long hostId, Pageable pageable);

    // 숙소 삭제 전 확인 (명세 7.4): 이 숙소의 객실에 체크아웃 전인 예약이 있는지.
    // "체크아웃 전"은 회원 탈퇴(5.4)와 같은 기준으로 체크아웃 날짜가 오늘 이후(오늘 포함)인 예약이다.
    @Query("""
            select count(r) > 0 from Reservation r
            where r.room.accommodation.id = :accommodationId
              and r.status in :statuses
              and r.check_out_date >= :today
            """)
    boolean existsActiveReservation(@Param("accommodationId") Long accommodationId,
                                    @Param("statuses") List<ReservationStatus> statuses,
                                    @Param("today") LocalDate today);
}
