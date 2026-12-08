package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.AccommodationSearchCondition;
import com.kdt.reservation.accommodation.dto.AccommodationSummaryResponse;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.feature.Feature;
import com.kdt.reservation.feature.FeatureRepository;
import com.kdt.reservation.feature.FeatureTarget;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.review.ReviewService;
import com.kdt.reservation.review.ReviewSummary;
import com.kdt.reservation.room.RoomFeatureRepository;
import com.kdt.reservation.room.RoomImageRepository;
import com.kdt.reservation.room.RoomRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

// AccommodationService 테스트 (숙소 목록 조회·필터링, api-spec 6.1)
@ExtendWith(MockitoExtension.class)
class AccommodationListServiceTest {

    private static final Pageable DEFAULT_PAGE = PageRequest.of(0, 20);
    private static final List<ReservationStatus> ACTIVE_STATUSES = List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    @Mock
    private AccommodationRepository accommodationRepository;

    @Mock
    private AccommodationImageRepository accommodationImageRepository;

    @Mock
    private AccommodationFeatureRepository accommodationFeatureRepository;

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomImageRepository roomImageRepository;

    @Mock
    private RoomFeatureRepository roomFeatureRepository;

    @Mock
    private ReviewService reviewService;

    @Mock
    private AccommodationSearchRepository accommodationSearchRepository;

    @Mock
    private FeatureRepository featureRepository;

    @InjectMocks
    private AccommodationService accommodationService;

    @Test
    @DisplayName("minPrice가 maxPrice보다 크면 INVALID_PRICE_RANGE를 던지고 조회하지 않는다")
    void getList_invalidPriceRange() {
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                null, null, null, 200000, 100000, null, null, null, AccommodationSort.LATEST);

        assertThatThrownBy(() -> accommodationService.getList(condition, DEFAULT_PAGE))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_PRICE_RANGE);

        verifyNoInteractions(accommodationSearchRepository);
    }

    @Test
    @DisplayName("checkIn과 checkOut 중 하나만 보내면 INVALID_DATE_RANGE를 던진다")
    void getList_onlyCheckIn() {
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                null, null, null, null, null, null, LocalDate.of(2026, 12, 24), null, AccommodationSort.LATEST);

        assertThatThrownBy(() -> accommodationService.getList(condition, DEFAULT_PAGE))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_DATE_RANGE);

        verifyNoInteractions(accommodationSearchRepository);
    }

    @Test
    @DisplayName("checkOut이 checkIn보다 뒤가 아니면 INVALID_DATE_RANGE를 던진다")
    void getList_checkOutNotAfterCheckIn() {
        LocalDate sameDay = LocalDate.of(2026, 12, 24);
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                null, null, null, null, null, null, sameDay, sameDay, AccommodationSort.LATEST);

        assertThatThrownBy(() -> accommodationService.getList(condition, DEFAULT_PAGE))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_DATE_RANGE);

        verifyNoInteractions(accommodationSearchRepository);
    }

    @Test
    @DisplayName("없는 편의시설 id를 보내면 INVALID_FEATURE를 던진다")
    void getList_featureNotFound() {
        given(featureRepository.findAllById(List.of(1L, 999L)))
                .willReturn(List.of(feature(1L, FeatureTarget.ACCOMMODATION)));
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                null, null, List.of(1L, 999L), null, null, null, null, null, AccommodationSort.LATEST);

        assertThatThrownBy(() -> accommodationService.getList(condition, DEFAULT_PAGE))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FEATURE);

        verifyNoInteractions(accommodationSearchRepository);
    }

    @Test
    @DisplayName("객실용 편의시설 id를 보내면 INVALID_FEATURE를 던진다")
    void getList_roomFeature() {
        given(featureRepository.findAllById(List.of(1L, 21L)))
                .willReturn(List.of(feature(1L, FeatureTarget.ACCOMMODATION), feature(21L, FeatureTarget.ROOM)));
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                null, null, List.of(1L, 21L), null, null, null, null, null, AccommodationSort.LATEST);

        assertThatThrownBy(() -> accommodationService.getList(condition, DEFAULT_PAGE))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FEATURE);

        verifyNoInteractions(accommodationSearchRepository);
    }

    // 조건이 없을 때: 조건을 끄는 값으로 조회하고, 찾은 id 순서대로 대표 이미지·최저가·리뷰 요약을 붙이는지 확인
    @Test
    @DisplayName("조건 없이 조회하면 찾은 순서대로 숙소 정보를 조합해 돌려준다")
    void getList_success() {
        List<Long> ids = List.of(2L, 1L);
        Page<Long> idPage = new PageImpl<>(ids, DEFAULT_PAGE, 2);
        given(accommodationSearchRepository.searchIdsLatest(
                any(), any(), anyBoolean(), any(), anyLong(), anyBoolean(),
                any(), any(), any(), anyBoolean(), any(), any(), any(), any()))
                .willReturn(idPage);
        // 2번 숙소만 판매 중인 객실과 이미지가 있다
        given(accommodationSearchRepository.findMinPrices(ids))
                .willReturn(Collections.singletonList(new Object[]{2L, 89000}));
        given(accommodationSearchRepository.findThumbnails(ids))
                .willReturn(Collections.singletonList(new Object[]{2L, "/images/2026/11/a1b2c3.jpg"}));
        given(reviewService.getReviewSummaries(ids))
                .willReturn(Map.of(2L, new ReviewSummary(2L, 37, 4.5), 1L, ReviewSummary.empty(1L)));
        // DB 가 돌려주는 순서는 찾은 순서와 다를 수 있다
        given(accommodationRepository.findAllById(ids))
                .willReturn(List.of(accommodation(1L, "새로 등록한 펜션"), accommodation(2L, "해운대 오션뷰 호텔")));
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                " ", null, null, null, null, null, null, null, AccommodationSort.LATEST);

        Page<AccommodationSummaryResponse> result = accommodationService.getList(condition, DEFAULT_PAGE);

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent()).hasSize(2);
        AccommodationSummaryResponse first = result.getContent().get(0);
        assertThat(first.accommodationId()).isEqualTo(2L);
        assertThat(first.name()).isEqualTo("해운대 오션뷰 호텔");
        assertThat(first.thumbnailUrl()).isEqualTo("/images/2026/11/a1b2c3.jpg");
        assertThat(first.minPrice()).isEqualTo(89000);
        assertThat(first.averageRating()).isEqualTo(4.5);
        assertThat(first.reviewCount()).isEqualTo(37);
        AccommodationSummaryResponse second = result.getContent().get(1);
        assertThat(second.accommodationId()).isEqualTo(1L);
        assertThat(second.thumbnailUrl()).isNull();
        assertThat(second.minPrice()).isNull();
        assertThat(second.averageRating()).isEqualTo(0.0);
        assertThat(second.reviewCount()).isEqualTo(0);

        verify(accommodationSearchRepository).searchIdsLatest(
                null, null, false, List.of(-1L), 0L, false,
                null, null, null, false, null, null, ACTIVE_STATUSES, DEFAULT_PAGE);
        verify(featureRepository, never()).findAllById(any());
    }

    // 조건이 있을 때: 중복 id 를 한 번으로 세고, 객실·날짜 조건을 켠 값으로 정렬에 맞는 조회를 부르는지 확인
    @Test
    @DisplayName("조건과 가격 정렬을 보내면 그 값으로 가격순 조회를 호출한다")
    void getList_withConditions() {
        LocalDate checkIn = LocalDate.of(2026, 12, 24);
        LocalDate checkOut = LocalDate.of(2026, 12, 26);
        Pageable secondPage = PageRequest.of(1, 10);
        Page<Long> emptyPage = new PageImpl<>(List.of(), secondPage, 0);
        given(featureRepository.findAllById(List.of(1L, 2L)))
                .willReturn(List.of(feature(1L, FeatureTarget.ACCOMMODATION), feature(2L, FeatureTarget.ACCOMMODATION)));
        given(accommodationSearchRepository.searchIdsPriceAsc(
                any(), any(), anyBoolean(), any(), anyLong(), anyBoolean(),
                any(), any(), any(), anyBoolean(), any(), any(), any(), any()))
                .willReturn(emptyPage);
        AccommodationSearchCondition condition = new AccommodationSearchCondition(
                "BUSAN", AccommodationType.HOTEL, List.of(1L, 2L, 1L), 50000, 200000, 2,
                checkIn, checkOut, AccommodationSort.PRICE_ASC);

        Page<AccommodationSummaryResponse> result = accommodationService.getList(condition, secondPage);

        assertThat(result.getContent()).isEmpty();
        verify(accommodationSearchRepository).searchIdsPriceAsc(
                "BUSAN", AccommodationType.HOTEL, true, List.of(1L, 2L), 2L, true,
                50000, 200000, 2, true, checkIn, checkOut, ACTIVE_STATUSES, secondPage);
        // 결과가 없으면 추가 조회를 하지 않는다
        verify(accommodationRepository, never()).findAllById(any());
        verifyNoInteractions(reviewService);
    }

    private Feature feature(Long id, FeatureTarget target) {
        Feature feature = new Feature();
        feature.setId(id);
        feature.setFeatureTarget(target);
        return feature;
    }

    private Accommodation accommodation(Long id, String name) {
        Accommodation accommodation = new Accommodation();
        accommodation.setId(id);
        accommodation.setName(name);
        accommodation.setType(AccommodationType.HOTEL);
        accommodation.setRegion("BUSAN");
        accommodation.setAddress("부산 해운대구 해운대해변로 100");
        return accommodation;
    }
}
