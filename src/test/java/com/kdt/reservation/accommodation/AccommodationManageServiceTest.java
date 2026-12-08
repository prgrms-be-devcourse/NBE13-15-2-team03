package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.CreateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.CreateAccommodationResponse;
import com.kdt.reservation.accommodation.dto.MyAccommodationResponse;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationResponse;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.feature.Feature;
import com.kdt.reservation.feature.FeatureCategory;
import com.kdt.reservation.feature.FeatureRepository;
import com.kdt.reservation.feature.FeatureTarget;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.review.ReviewService;
import com.kdt.reservation.room.RoomFeatureRepository;
import com.kdt.reservation.room.RoomImageRepository;
import com.kdt.reservation.room.RoomRepository;
import com.kdt.reservation.user.UserService;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// AccommodationService 테스트 (숙소 관리: 내 목록·등록·수정·삭제, api-spec 7절)
@ExtendWith(MockitoExtension.class)
class AccommodationManageServiceTest {

    private static final Long HOST_ID = 7L;
    private static final Long OTHER_HOST_ID = 8L;
    private static final Long ACCOMMODATION_ID = 12L;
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

    @Mock
    private UserService userService;

    @InjectMocks
    private AccommodationService accommodationService;

    @Captor
    private ArgumentCaptor<Accommodation> accommodationCaptor;

    @Captor
    private ArgumentCaptor<List<AccommodationImage>> imagesCaptor;

    @Captor
    private ArgumentCaptor<List<AccommodationFeature>> featuresCaptor;

    // ===== 7.1 내 숙소 목록 =====

    @Test
    @DisplayName("내 숙소 목록은 숙소마다 대표 이미지와 객실 수를 붙여 돌려준다")
    void getMyList_success() {
        Pageable pageRequest = PageRequest.of(0, 20);
        Accommodation first = accommodation(ACCOMMODATION_ID, HOST_ID);
        Accommodation second = accommodation(13L, HOST_ID);
        Page<Accommodation> page = new PageImpl<>(List.of(first, second), pageRequest, 2);
        given(accommodationRepository.findActiveByHostId(HOST_ID, pageRequest)).willReturn(page);
        // 12번 숙소만 이미지와 객실이 있다
        given(accommodationSearchRepository.findThumbnails(List.of(ACCOMMODATION_ID, 13L)))
                .willReturn(Collections.singletonList(new Object[]{ACCOMMODATION_ID, "/images/2026/11/a1b2c3.jpg"}));
        given(roomRepository.countActiveByAccommodationIds(List.of(ACCOMMODATION_ID, 13L)))
                .willReturn(Collections.singletonList(new Object[]{ACCOMMODATION_ID, 4L}));

        Page<MyAccommodationResponse> result = accommodationService.getMyList(HOST_ID, pageRequest);

        assertThat(result.getTotalElements()).isEqualTo(2);
        MyAccommodationResponse firstItem = result.getContent().get(0);
        assertThat(firstItem.accommodationId()).isEqualTo(ACCOMMODATION_ID);
        assertThat(firstItem.thumbnailUrl()).isEqualTo("/images/2026/11/a1b2c3.jpg");
        assertThat(firstItem.roomCount()).isEqualTo(4);
        MyAccommodationResponse secondItem = result.getContent().get(1);
        assertThat(secondItem.accommodationId()).isEqualTo(13L);
        assertThat(secondItem.thumbnailUrl()).isNull();
        assertThat(secondItem.roomCount()).isEqualTo(0);
    }

    // ===== 7.2 숙소 등록 =====

    @Test
    @DisplayName("숙소를 등록하면 토큰의 회원을 호스트로 저장하고 이미지와 편의시설을 순서대로 붙인다")
    void create_success() {
        Users host = mock(Users.class);
        given(userService.findActiveUser(HOST_ID)).willReturn(host);
        Feature parking = feature(1L, FeatureTarget.ACCOMMODATION);
        Feature pool = feature(2L, FeatureTarget.ACCOMMODATION);
        given(featureRepository.findAllById(List.of(1L, 2L))).willReturn(List.of(parking, pool));
        // DB 가 id 를 매겨 주는 것을 흉내 낸다
        given(accommodationRepository.save(any(Accommodation.class))).willAnswer(invocation -> {
            Accommodation saved = invocation.getArgument(0);
            saved.setId(ACCOMMODATION_ID);
            return saved;
        });
        CreateAccommodationRequest request = new CreateAccommodationRequest(
                "  해운대 오션뷰 호텔  ", "해변까지 걸어서 3분 거리입니다.", AccommodationType.HOTEL, Region.BUSAN,
                "부산 해운대구 해운대해변로 100", "본관",
                List.of("/images/first.jpg", "/images/second.jpg"), List.of(1L, 2L));

        CreateAccommodationResponse response = accommodationService.create(HOST_ID, request);

        assertThat(response.accommodationId()).isEqualTo(ACCOMMODATION_ID);

        verify(accommodationRepository).save(accommodationCaptor.capture());
        Accommodation saved = accommodationCaptor.getValue();
        assertThat(saved.getUser()).isSameAs(host);
        assertThat(saved.getName()).isEqualTo("해운대 오션뷰 호텔");
        assertThat(saved.getDescription()).isEqualTo("해변까지 걸어서 3분 거리입니다.");
        assertThat(saved.getType()).isEqualTo(AccommodationType.HOTEL);
        assertThat(saved.getRegion()).isEqualTo("BUSAN");
        assertThat(saved.getAddress()).isEqualTo("부산 해운대구 해운대해변로 100");
        assertThat(saved.getAddress_detail()).isEqualTo("본관");

        verify(accommodationImageRepository).saveAll(imagesCaptor.capture());
        assertThat(imagesCaptor.getValue()).extracting(AccommodationImage::getUrl)
                .containsExactly("/images/first.jpg", "/images/second.jpg");
        assertThat(imagesCaptor.getValue()).allSatisfy(image -> assertThat(image.getAccommodation()).isSameAs(saved));

        verify(accommodationFeatureRepository).saveAll(featuresCaptor.capture());
        assertThat(featuresCaptor.getValue()).extracting(AccommodationFeature::getFeature)
                .containsExactly(parking, pool);
    }

    @Test
    @DisplayName("이미지와 편의시설 없이 등록하면 숙소만 저장한다")
    void create_withoutImagesAndFeatures() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        CreateAccommodationRequest request = new CreateAccommodationRequest(
                "해운대 오션뷰 호텔", null, AccommodationType.HOTEL, Region.BUSAN,
                "부산 해운대구 해운대해변로 100", "본관", null, null);

        accommodationService.create(HOST_ID, request);

        verify(accommodationRepository).save(any(Accommodation.class));
        verify(accommodationImageRepository, never()).saveAll(any());
        verify(accommodationFeatureRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("객실용 편의시설 id로 등록하면 INVALID_FEATURE를 던지고 저장하지 않는다")
    void create_roomFeature() {
        given(userService.findActiveUser(HOST_ID)).willReturn(mock(Users.class));
        given(featureRepository.findAllById(List.of(21L))).willReturn(List.of(feature(21L, FeatureTarget.ROOM)));
        CreateAccommodationRequest request = new CreateAccommodationRequest(
                "해운대 오션뷰 호텔", null, AccommodationType.HOTEL, Region.BUSAN,
                "부산 해운대구 해운대해변로 100", "본관", null, List.of(21L));

        assertThatThrownBy(() -> accommodationService.create(HOST_ID, request))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FEATURE);

        verify(accommodationRepository, never()).save(any());
    }

    // ===== 7.3 숙소 수정 =====

    @Test
    @DisplayName("보낸 필드가 하나도 없으면 INVALID_INPUT을 던진다")
    void update_empty() {
        UpdateAccommodationRequest request = new UpdateAccommodationRequest(
                null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> accommodationService.update(HOST_ID, ACCOMMODATION_ID, request))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_INPUT);

        verify(accommodationRepository, never()).findActiveById(anyLong());
    }

    @Test
    @DisplayName("없거나 삭제된 숙소를 수정하려 하면 ACCOMMODATION_NOT_FOUND를 던진다")
    void update_notFound() {
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> accommodationService.update(HOST_ID, ACCOMMODATION_ID, nameOnly("새 이름")))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ACCOMMODATION_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 숙소를 수정하려 하면 NOT_ACCOMMODATION_OWNER를 던지고 바꾸지 않는다")
    void update_notOwner() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, OTHER_HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));

        assertThatThrownBy(() -> accommodationService.update(HOST_ID, ACCOMMODATION_ID, nameOnly("새 이름")))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NOT_ACCOMMODATION_OWNER);

        assertThat(accommodation.getName()).isEqualTo("해운대 오션뷰 호텔");
        verify(accommodationRepository, never()).saveAndFlush(any());
    }

    // 보낸 필드만 바뀌고, 이미지·편의시설은 보내지 않았으므로 그대로 두는지 확인
    @Test
    @DisplayName("이름만 보내면 이름만 바꾸고 이미지와 편의시설은 건드리지 않는다")
    void update_nameOnly() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(accommodationImageRepository.findUrlsByAccommodationId(ACCOMMODATION_ID))
                .willReturn(List.of("/images/first.jpg"));
        Feature parking = feature(1L, FeatureTarget.ACCOMMODATION);
        given(accommodationFeatureRepository.findFeaturesByAccommodationId(ACCOMMODATION_ID))
                .willReturn(List.of(parking));

        UpdateAccommodationResponse response =
                accommodationService.update(HOST_ID, ACCOMMODATION_ID, nameOnly("해운대 오션뷰 호텔 신관"));

        assertThat(response.accommodationId()).isEqualTo(ACCOMMODATION_ID);
        assertThat(response.name()).isEqualTo("해운대 오션뷰 호텔 신관");
        assertThat(response.address()).isEqualTo("부산 해운대구 해운대해변로 100");
        assertThat(response.imageUrls()).containsExactly("/images/first.jpg");
        assertThat(response.features()).hasSize(1);
        assertThat(response.features().get(0).featureId()).isEqualTo(1L);
        assertThat(response.updatedAt()).isNotNull();

        verify(accommodationRepository).saveAndFlush(accommodation);
        verify(accommodationImageRepository, never()).deleteAllByAccommodationId(anyLong());
        verify(accommodationFeatureRepository, never()).deleteAllByAccommodationId(anyLong());
        verify(featureRepository, never()).findAllById(any());
    }

    // 목록을 보내면 기존 것을 모두 지우고 보낸 목록으로 다시 저장하는지, 빈 배열이면 지우기만 하는지 확인
    @Test
    @DisplayName("이미지 목록과 빈 편의시설 배열을 보내면 이미지는 교체하고 편의시설은 모두 지운다")
    void update_replaceImagesAndClearFeatures() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        UpdateAccommodationRequest request = new UpdateAccommodationRequest(
                null, null, null, Region.JEJU, null, null, List.of("/images/new.jpg"), List.of());

        accommodationService.update(HOST_ID, ACCOMMODATION_ID, request);

        assertThat(accommodation.getRegion()).isEqualTo("JEJU");
        verify(accommodationImageRepository).deleteAllByAccommodationId(ACCOMMODATION_ID);
        verify(accommodationImageRepository).saveAll(imagesCaptor.capture());
        assertThat(imagesCaptor.getValue()).extracting(AccommodationImage::getUrl).containsExactly("/images/new.jpg");
        verify(accommodationFeatureRepository).deleteAllByAccommodationId(ACCOMMODATION_ID);
        verify(accommodationFeatureRepository, never()).saveAll(any());
    }

    // ===== 7.4 숙소 삭제 =====

    @Test
    @DisplayName("체크아웃 전 예약이 있으면 ACCOMMODATION_HAS_ACTIVE_RESERVATION을 던지고 삭제하지 않는다")
    void delete_hasActiveReservation() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(accommodationRepository.existsActiveReservation(eq(ACCOMMODATION_ID), eq(ACTIVE_STATUSES), any(LocalDate.class)))
                .willReturn(true);

        assertThatThrownBy(() -> accommodationService.delete(HOST_ID, ACCOMMODATION_ID))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ACCOMMODATION_HAS_ACTIVE_RESERVATION);

        assertThat(accommodation.getDeleted_at()).isNull();
        verify(roomRepository, never()).softDeleteAllByAccommodationId(anyLong(), any());
    }

    @Test
    @DisplayName("남의 숙소를 삭제하려 하면 NOT_ACCOMMODATION_OWNER를 던진다")
    void delete_notOwner() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, OTHER_HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));

        assertThatThrownBy(() -> accommodationService.delete(HOST_ID, ACCOMMODATION_ID))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NOT_ACCOMMODATION_OWNER);

        assertThat(accommodation.getDeleted_at()).isNull();
    }

    @Test
    @DisplayName("숙소를 삭제하면 삭제 시각을 기록하고 소속 객실도 같은 시각으로 삭제 처리한다")
    void delete_success() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(accommodationRepository.existsActiveReservation(eq(ACCOMMODATION_ID), eq(ACTIVE_STATUSES), any(LocalDate.class)))
                .willReturn(false);

        accommodationService.delete(HOST_ID, ACCOMMODATION_ID);

        ArgumentCaptor<LocalDateTime> deletedAtCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(roomRepository).softDeleteAllByAccommodationId(eq(ACCOMMODATION_ID), deletedAtCaptor.capture());
        assertThat(accommodation.getDeleted_at()).isNotNull();
        assertThat(accommodation.getDeleted_at()).isEqualTo(deletedAtCaptor.getValue());
    }

    private UpdateAccommodationRequest nameOnly(String name) {
        return new UpdateAccommodationRequest(name, null, null, null, null, null, null, null);
    }

    // hostId 가 등록한 숙소
    private Accommodation accommodation(Long id, Long hostId) {
        Users host = mock(Users.class);
        // 호스트 id 를 읽지 않는 테스트도 있으므로 lenient 로 둔다
        org.mockito.Mockito.lenient().when(host.getId()).thenReturn(hostId);
        Accommodation accommodation = new Accommodation();
        accommodation.setId(id);
        accommodation.setUser(host);
        accommodation.setName("해운대 오션뷰 호텔");
        accommodation.setType(AccommodationType.HOTEL);
        accommodation.setRegion("BUSAN");
        accommodation.setAddress("부산 해운대구 해운대해변로 100");
        accommodation.setAddress_detail("본관");
        return accommodation;
    }

    private Feature feature(Long id, FeatureTarget target) {
        Feature feature = new Feature();
        feature.setId(id);
        feature.setCode("FEATURE_" + id);
        feature.setName("편의시설 " + id);
        feature.setFeatureCategory(FeatureCategory.FACILITY);
        feature.setFeatureTarget(target);
        return feature;
    }
}
