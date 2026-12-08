package com.kdt.reservation.room;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.feature.Feature;
import com.kdt.reservation.feature.FeatureCategory;
import com.kdt.reservation.feature.FeatureRepository;
import com.kdt.reservation.feature.FeatureTarget;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.room.dto.CreateRoomRequest;
import com.kdt.reservation.room.dto.CreateRoomResponse;
import com.kdt.reservation.room.dto.UpdateRoomRequest;
import com.kdt.reservation.room.dto.UpdateRoomResponse;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

// RoomService 테스트 (객실 관리: 등록·수정·삭제, api-spec 8절)
@ExtendWith(MockitoExtension.class)
class RoomServiceTest {

    private static final Long HOST_ID = 7L;
    private static final Long OTHER_HOST_ID = 8L;
    private static final Long ACCOMMODATION_ID = 12L;
    private static final Long ROOM_ID = 101L;
    private static final List<ReservationStatus> ACTIVE_STATUSES = List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    @Mock
    private RoomRepository roomRepository;

    @Mock
    private RoomImageRepository roomImageRepository;

    @Mock
    private RoomFeatureRepository roomFeatureRepository;

    @Mock
    private AccommodationRepository accommodationRepository;

    @Mock
    private FeatureRepository featureRepository;

    @InjectMocks
    private RoomService roomService;

    @Captor
    private ArgumentCaptor<Room> roomCaptor;

    @Captor
    private ArgumentCaptor<List<RoomImage>> imagesCaptor;

    @Captor
    private ArgumentCaptor<List<RoomFeature>> featuresCaptor;

    // ===== 8.1 객실 등록 =====

    @Test
    @DisplayName("객실을 등록하면 주소의 숙소에 저장하고 이미지와 편의시설을 순서대로 붙인다")
    void create_success() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        Feature bathtub = feature(21L, FeatureTarget.ROOM);
        Feature spa = feature(22L, FeatureTarget.ROOM);
        given(featureRepository.findAllById(List.of(21L, 22L))).willReturn(List.of(bathtub, spa));
        // DB 가 id 를 매겨 주는 것을 흉내 낸다. Room 은 setId 가 없어서 필드에 직접 넣는다
        given(roomRepository.save(any(Room.class))).willAnswer(invocation -> {
            Room saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", ROOM_ID);
            return saved;
        });
        // 추가 요금과 판매 여부는 보내지 않는다
        CreateRoomRequest request = new CreateRoomRequest(
                "  디럭스 더블  ", "오션뷰, 더블 침대 1개", 120000, RoomGrade.DELUXE, 2, 3, null, null,
                List.of("/images/first.jpg", "/images/second.jpg"), List.of(21L, 22L));

        CreateRoomResponse response = roomService.create(HOST_ID, ACCOMMODATION_ID, request);

        assertThat(response.roomId()).isEqualTo(ROOM_ID);

        verify(roomRepository).save(roomCaptor.capture());
        Room saved = roomCaptor.getValue();
        assertThat(saved.getAccommodation()).isSameAs(accommodation);
        assertThat(saved.getName()).isEqualTo("디럭스 더블");
        assertThat(saved.getDescription()).isEqualTo("오션뷰, 더블 침대 1개");
        assertThat(saved.getPrice()).isEqualTo(120000);
        assertThat(saved.getGrade()).isEqualTo(RoomGrade.DELUXE);
        assertThat(saved.getStandard_capacity()).isEqualTo(2);
        assertThat(saved.getMax_capacity()).isEqualTo(3);
        // 보내지 않은 값은 기본값
        assertThat(saved.getExtra_person_fee()).isEqualTo(0);
        assertThat(saved.isAvailable()).isTrue();

        verify(roomImageRepository).saveAll(imagesCaptor.capture());
        assertThat(imagesCaptor.getValue()).extracting(RoomImage::getUrl)
                .containsExactly("/images/first.jpg", "/images/second.jpg");
        assertThat(imagesCaptor.getValue()).allSatisfy(image -> assertThat(image.getRoom()).isSameAs(saved));

        verify(roomFeatureRepository).saveAll(featuresCaptor.capture());
        assertThat(featuresCaptor.getValue()).extracting(RoomFeature::getFeature)
                .containsExactly(bathtub, spa);
        assertThat(featuresCaptor.getValue()).allSatisfy(roomFeature -> {
            assertThat(roomFeature.getRoom()).isSameAs(saved);
            assertThat(roomFeature.getId().getRoom_id()).isEqualTo(ROOM_ID);
        });
        assertThat(featuresCaptor.getValue()).extracting(roomFeature -> roomFeature.getId().getFeature_id())
                .containsExactly(21L, 22L);
    }

    @Test
    @DisplayName("없거나 삭제된 숙소에 등록하려 하면 ACCOMMODATION_NOT_FOUND를 던진다")
    void create_accommodationNotFound() {
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.create(HOST_ID, ACCOMMODATION_ID, createRequest(2, 3, null)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ACCOMMODATION_NOT_FOUND);

        verify(roomRepository, never()).save(any());
    }

    @Test
    @DisplayName("남의 숙소에 등록하려 하면 NOT_ACCOMMODATION_OWNER를 던지고 저장하지 않는다")
    void create_notOwner() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, OTHER_HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));

        assertThatThrownBy(() -> roomService.create(HOST_ID, ACCOMMODATION_ID, createRequest(2, 3, null)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NOT_ACCOMMODATION_OWNER);

        verify(roomRepository, never()).save(any());
    }

    @Test
    @DisplayName("최대 인원이 기준 인원보다 작으면 INVALID_CAPACITY를 던지고 저장하지 않는다")
    void create_invalidCapacity() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));

        assertThatThrownBy(() -> roomService.create(HOST_ID, ACCOMMODATION_ID, createRequest(3, 2, null)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_CAPACITY);

        verify(roomRepository, never()).save(any());
    }

    @Test
    @DisplayName("숙소용 편의시설 id로 등록하면 INVALID_FEATURE를 던지고 저장하지 않는다")
    void create_accommodationFeature() {
        Accommodation accommodation = accommodation(ACCOMMODATION_ID, HOST_ID);
        given(accommodationRepository.findActiveById(ACCOMMODATION_ID)).willReturn(Optional.of(accommodation));
        given(featureRepository.findAllById(List.of(1L)))
                .willReturn(List.of(feature(1L, FeatureTarget.ACCOMMODATION)));

        assertThatThrownBy(() -> roomService.create(HOST_ID, ACCOMMODATION_ID, createRequest(2, 3, List.of(1L))))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_FEATURE);

        verify(roomRepository, never()).save(any());
    }

    // ===== 8.2 객실 수정 =====

    @Test
    @DisplayName("보낸 필드가 하나도 없으면 INVALID_INPUT을 던진다")
    void update_empty() {
        UpdateRoomRequest request = new UpdateRoomRequest(
                null, null, null, null, null, null, null, null, null, null);

        assertThatThrownBy(() -> roomService.update(HOST_ID, ROOM_ID, request))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_INPUT);

        verify(roomRepository, never()).findActiveById(anyLong());
    }

    @Test
    @DisplayName("없거나 삭제된 객실을 수정하려 하면 ROOM_NOT_FOUND를 던진다")
    void update_notFound() {
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> roomService.update(HOST_ID, ROOM_ID, priceOnly(135000)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ROOM_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 숙소의 객실을 수정하려 하면 NOT_ACCOMMODATION_OWNER를 던지고 바꾸지 않는다")
    void update_notOwner() {
        Room room = room(ROOM_ID, OTHER_HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.update(HOST_ID, ROOM_ID, priceOnly(135000)))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NOT_ACCOMMODATION_OWNER);

        assertThat(room.getPrice()).isEqualTo(120000);
        verify(roomRepository, never()).saveAndFlush(any());
    }

    // 보낸 필드만 바뀌고, 이미지·편의시설은 보내지 않았으므로 그대로 두는지 확인
    @Test
    @DisplayName("가격과 판매 중지만 보내면 그 둘만 바꾸고 이미지와 편의시설은 건드리지 않는다")
    void update_priceAndStopSelling() {
        Room room = room(ROOM_ID, HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));
        given(roomImageRepository.findUrlsByRoomId(ROOM_ID)).willReturn(List.of("/images/first.jpg"));
        given(roomFeatureRepository.findFeaturesByRoomId(ROOM_ID))
                .willReturn(List.of(feature(21L, FeatureTarget.ROOM)));
        UpdateRoomRequest request = new UpdateRoomRequest(
                null, null, 135000, null, null, null, null, false, null, null);

        UpdateRoomResponse response = roomService.update(HOST_ID, ROOM_ID, request);

        assertThat(response.roomId()).isEqualTo(ROOM_ID);
        assertThat(response.accommodationId()).isEqualTo(ACCOMMODATION_ID);
        assertThat(response.price()).isEqualTo(135000);
        assertThat(response.isAvailable()).isFalse();
        // 보내지 않은 값은 그대로
        assertThat(response.name()).isEqualTo("디럭스 더블");
        assertThat(response.standardCapacity()).isEqualTo(2);
        assertThat(response.maxCapacity()).isEqualTo(3);
        assertThat(response.extraPersonFee()).isEqualTo(20000);
        assertThat(response.imageUrls()).containsExactly("/images/first.jpg");
        assertThat(response.features()).hasSize(1);
        assertThat(response.features().get(0).featureId()).isEqualTo(21L);
        assertThat(response.updatedAt()).isNotNull();

        verify(roomRepository).saveAndFlush(room);
        verify(roomImageRepository, never()).deleteAllByRoomId(anyLong());
        verify(roomFeatureRepository, never()).deleteAllByRoomId(anyLong());
        verify(featureRepository, never()).findAllById(any());
    }

    // 기준 인원만 4로 올리면 지금 최대 인원(3)보다 커지므로 거절해야 한다
    @Test
    @DisplayName("인원은 수정 후의 값으로 검사해서 최대 인원이 작아지면 INVALID_CAPACITY를 던진다")
    void update_invalidCapacityAfterChange() {
        Room room = room(ROOM_ID, HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));
        UpdateRoomRequest request = new UpdateRoomRequest(
                null, null, null, null, 4, null, null, null, null, null);

        assertThatThrownBy(() -> roomService.update(HOST_ID, ROOM_ID, request))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.INVALID_CAPACITY);

        assertThat(room.getStandard_capacity()).isEqualTo(2);
        verify(roomRepository, never()).saveAndFlush(any());
    }

    // 목록을 보내면 기존 것을 모두 지우고 보낸 목록으로 다시 저장하는지, 빈 배열이면 지우기만 하는지 확인
    @Test
    @DisplayName("이미지 목록과 빈 편의시설 배열을 보내면 이미지는 교체하고 편의시설은 모두 지운다")
    void update_replaceImagesAndClearFeatures() {
        Room room = room(ROOM_ID, HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));
        UpdateRoomRequest request = new UpdateRoomRequest(
                null, null, null, RoomGrade.SUITE, null, null, null, null, List.of("/images/new.jpg"), List.of());

        roomService.update(HOST_ID, ROOM_ID, request);

        assertThat(room.getGrade()).isEqualTo(RoomGrade.SUITE);
        verify(roomImageRepository).deleteAllByRoomId(ROOM_ID);
        verify(roomImageRepository).saveAll(imagesCaptor.capture());
        assertThat(imagesCaptor.getValue()).extracting(RoomImage::getUrl).containsExactly("/images/new.jpg");
        verify(roomFeatureRepository).deleteAllByRoomId(ROOM_ID);
        verify(roomFeatureRepository, never()).saveAll(any());
    }

    // ===== 8.3 객실 삭제 =====

    @Test
    @DisplayName("체크아웃 전 예약이 있으면 ROOM_HAS_ACTIVE_RESERVATION을 던지고 삭제하지 않는다")
    void delete_hasActiveReservation() {
        Room room = room(ROOM_ID, HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));
        given(roomRepository.existsActiveReservation(eq(ROOM_ID), eq(ACTIVE_STATUSES), any(LocalDate.class)))
                .willReturn(true);

        assertThatThrownBy(() -> roomService.delete(HOST_ID, ROOM_ID))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.ROOM_HAS_ACTIVE_RESERVATION);

        assertThat(room.getDeleted_at()).isNull();
    }

    @Test
    @DisplayName("남의 숙소의 객실을 삭제하려 하면 NOT_ACCOMMODATION_OWNER를 던진다")
    void delete_notOwner() {
        Room room = room(ROOM_ID, OTHER_HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));

        assertThatThrownBy(() -> roomService.delete(HOST_ID, ROOM_ID))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("errorCode", ErrorCode.NOT_ACCOMMODATION_OWNER);

        assertThat(room.getDeleted_at()).isNull();
    }

    @Test
    @DisplayName("객실을 삭제하면 삭제 시각을 기록한다")
    void delete_success() {
        Room room = room(ROOM_ID, HOST_ID);
        given(roomRepository.findActiveById(ROOM_ID)).willReturn(Optional.of(room));
        given(roomRepository.existsActiveReservation(eq(ROOM_ID), eq(ACTIVE_STATUSES), any(LocalDate.class)))
                .willReturn(false);

        roomService.delete(HOST_ID, ROOM_ID);

        assertThat(room.getDeleted_at()).isNotNull();
    }

    // 이름·가격·등급은 고정하고 인원과 편의시설만 바꿔 쓰는 등록 요청
    private CreateRoomRequest createRequest(int standardCapacity, int maxCapacity, List<Long> featureIds) {
        return new CreateRoomRequest("디럭스 더블", null, 120000, RoomGrade.DELUXE,
                standardCapacity, maxCapacity, null, null, null, featureIds);
    }

    private UpdateRoomRequest priceOnly(int price) {
        return new UpdateRoomRequest(null, null, price, null, null, null, null, null, null, null);
    }

    // hostId 가 등록한 숙소
    private Accommodation accommodation(Long id, Long hostId) {
        Users host = mock(Users.class);
        // 호스트 id 를 읽지 않는 테스트도 있으므로 lenient 로 둔다
        lenient().when(host.getId()).thenReturn(hostId);
        Accommodation accommodation = new Accommodation();
        accommodation.setId(id);
        accommodation.setUser(host);
        accommodation.setName("해운대 오션뷰 호텔");
        return accommodation;
    }

    // hostId 의 숙소(12번)에 속한 객실. 기준 2명, 최대 3명, 12만 원, 판매 중
    private Room room(Long id, Long hostId) {
        Room room = new Room();
        ReflectionTestUtils.setField(room, "id", id);
        room.setAccommodation(accommodation(ACCOMMODATION_ID, hostId));
        room.setName("디럭스 더블");
        room.setDescription("오션뷰, 더블 침대 1개");
        room.setPrice(120000);
        room.setGrade(RoomGrade.DELUXE);
        room.setStandard_capacity(2);
        room.setMax_capacity(3);
        room.setExtra_person_fee(20000);
        room.setAvailable(true);
        return room;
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
