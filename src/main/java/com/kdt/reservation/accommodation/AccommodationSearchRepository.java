package com.kdt.reservation.accommodation;

import com.kdt.reservation.reservation.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

// 숙소 목록 조회(명세 6.1) 전용 조회 모음. 조건이 많아 AccommodationRepository 와 나눴다.
public interface AccommodationSearchRepository extends Repository<Accommodation, Long> {

    // 정렬별 조회 3개와 건수 조회가 함께 쓰는 조건절 (명세 6.1 필터 규칙)
    // - 보내지 않은 조건은 null(또는 false)로 넘긴다. "(:x is null or ...)" 형태라 그 조건은 무시된다.
    // - 편의시설: 보낸 id 를 모두 가진 숙소만 포함한다. (가진 개수 = 보낸 개수)
    // - 객실 조건(가격·인원·날짜): 삭제되지 않았고 판매 중인 객실 하나가 모든 조건을 동시에 만족해야 한다.
    // - 날짜: 그 객실에 기간이 겹치는 PENDING·CONFIRMED 예약이 없어야 한다.
    String FILTER = """
            where a.deleted_at is null
              and (:region is null or a.region = :region)
              and (:type is null or a.type = :type)
              and (:featureFilter = false or (
                    select count(af) from AccommodationFeature af
                    where af.accommodation.id = a.id
                      and af.feature.id in :featureIds
                  ) = :featureCount)
              and (:roomFilter = false or exists (
                    select 1 from Room fr
                    where fr.accommodation.id = a.id
                      and fr.deleted_at is null
                      and fr.available = true
                      and (:minPrice is null or fr.price >= :minPrice)
                      and (:maxPrice is null or fr.price <= :maxPrice)
                      and (:guestCount is null or fr.max_capacity >= :guestCount)
                      and (:dateFilter = false or not exists (
                            select 1 from Reservation res
                            where res.room.id = fr.id
                              and res.status in :activeStatuses
                              and res.check_in_date < :checkOut
                              and res.check_out_date > :checkIn
                          ))
                  ))
            """;

    String COUNT = "select count(a) from Accommodation a\n" + FILTER;

    // 가격 정렬용. 숙소마다 판매 중인 객실을 붙여 최저가(min)를 구한다. 객실이 없는 숙소도 남도록 left join 이다.
    String PRICE_SORT_FROM = """
            select a.id from Accommodation a
            left join Room r on r.accommodation.id = a.id and r.deleted_at is null and r.available = true
            """;

    // 최근 등록순
    @Query(value = "select a.id from Accommodation a\n" + FILTER + "order by a.created_at desc, a.id desc",
            countQuery = COUNT)
    Page<Long> searchIdsLatest(
            @Param("region") String region,
            @Param("type") AccommodationType type,
            @Param("featureFilter") boolean featureFilter,
            @Param("featureIds") List<Long> featureIds,
            @Param("featureCount") long featureCount,
            @Param("roomFilter") boolean roomFilter,
            @Param("minPrice") Integer minPrice,
            @Param("maxPrice") Integer maxPrice,
            @Param("guestCount") Integer guestCount,
            @Param("dateFilter") boolean dateFilter,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("activeStatuses") List<ReservationStatus> activeStatuses,
            Pageable pageable);

    // 최저가가 낮은 순. 판매 중인 객실이 없는 숙소(최저가 없음)는 맨 뒤로 보낸다.
    @Query(value = PRICE_SORT_FROM + FILTER
            + "group by a.id order by coalesce(min(r.price), 2147483647) asc, a.id desc",
            countQuery = COUNT)
    Page<Long> searchIdsPriceAsc(
            @Param("region") String region,
            @Param("type") AccommodationType type,
            @Param("featureFilter") boolean featureFilter,
            @Param("featureIds") List<Long> featureIds,
            @Param("featureCount") long featureCount,
            @Param("roomFilter") boolean roomFilter,
            @Param("minPrice") Integer minPrice,
            @Param("maxPrice") Integer maxPrice,
            @Param("guestCount") Integer guestCount,
            @Param("dateFilter") boolean dateFilter,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("activeStatuses") List<ReservationStatus> activeStatuses,
            Pageable pageable);

    // 최저가가 높은 순. 판매 중인 객실이 없는 숙소는 맨 뒤로 보낸다.
    @Query(value = PRICE_SORT_FROM + FILTER
            + "group by a.id order by coalesce(min(r.price), -1) desc, a.id desc",
            countQuery = COUNT)
    Page<Long> searchIdsPriceDesc(
            @Param("region") String region,
            @Param("type") AccommodationType type,
            @Param("featureFilter") boolean featureFilter,
            @Param("featureIds") List<Long> featureIds,
            @Param("featureCount") long featureCount,
            @Param("roomFilter") boolean roomFilter,
            @Param("minPrice") Integer minPrice,
            @Param("maxPrice") Integer maxPrice,
            @Param("guestCount") Integer guestCount,
            @Param("dateFilter") boolean dateFilter,
            @Param("checkIn") LocalDate checkIn,
            @Param("checkOut") LocalDate checkOut,
            @Param("activeStatuses") List<ReservationStatus> activeStatuses,
            Pageable pageable);

    // 숙소별 최저가. 각 행은 [숙소 id, 최저가] 이고, 판매 중인 객실이 없는 숙소는 결과에 없다.
    @Query("""
            select r.accommodation.id, min(r.price) from Room r
            where r.accommodation.id in :accommodationIds
              and r.deleted_at is null
              and r.available = true
            group by r.accommodation.id
            """)
    List<Object[]> findMinPrices(@Param("accommodationIds") List<Long> accommodationIds);

    // 숙소별 대표 이미지(id 가 가장 작은 이미지). 각 행은 [숙소 id, 이미지 주소] 이고, 이미지가 없는 숙소는 결과에 없다.
    @Query("""
            select i.accommodation.id, i.url from AccommodationImage i
            where i.id in (
                select min(i2.id) from AccommodationImage i2
                where i2.accommodation.id in :accommodationIds
                group by i2.accommodation.id
            )
            """)
    List<Object[]> findThumbnails(@Param("accommodationIds") List<Long> accommodationIds);
}
