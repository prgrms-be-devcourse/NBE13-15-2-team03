package com.kdt.reservation.room;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.feature.Feature;
import com.kdt.reservation.feature.FeatureRepository;
import com.kdt.reservation.feature.FeatureTarget;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.room.dto.CreateRoomRequest;
import com.kdt.reservation.room.dto.CreateRoomResponse;
import com.kdt.reservation.room.dto.UpdateRoomRequest;
import com.kdt.reservation.room.dto.UpdateRoomResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// 객실 관리 (명세 8절): 등록, 수정·판매 중지, 삭제
@Service
@RequiredArgsConstructor
public class RoomService {

    // 삭제를 막는 예약 상태 (명세 8.3)
    private static final List<ReservationStatus> ACTIVE_RESERVATION_STATUSES = List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    private final RoomRepository roomRepository;
    private final RoomImageRepository roomImageRepository;
    private final RoomFeatureRepository roomFeatureRepository;
    private final AccommodationRepository accommodationRepository;
    private final FeatureRepository featureRepository;

    // 8.1 객실 등록. 본인 숙소에만 객실을 추가할 수 있다.
    @Transactional
    public CreateRoomResponse create(Long userId, Long accommodationId, CreateRoomRequest request) {
        Accommodation accommodation = accommodationRepository.findActiveById(accommodationId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ACCOMMODATION_NOT_FOUND));
        checkOwner(accommodation, userId);
        validateCapacity(request.standardCapacity(), request.maxCapacity());
        List<Feature> features = findRoomFeatures(request.featureIds());

        Room room = new Room();
        room.setAccommodation(accommodation);
        room.setName(request.name().strip());
        room.setDescription(request.description());
        room.setPrice(request.price());
        room.setGrade(request.grade());
        room.setStandard_capacity(request.standardCapacity());
        room.setMax_capacity(request.maxCapacity());
        // 보내지 않은 값은 기본값을 쓴다: 추가 요금 0, 판매 중(true)
        room.setExtra_person_fee(request.extraPersonFee() == null ? 0 : request.extraPersonFee());
        room.setAvailable(request.isAvailable() == null || request.isAvailable());
        roomRepository.save(room);

        saveImages(room, request.imageUrls());
        saveFeatures(room, features);
        return new CreateRoomResponse(room.getId());
    }

    // 8.2 객실 수정. 보낸 필드만 바꾼다. 판매 중지는 isAvailable 을 false 로 보내서 처리한다.
    @Transactional
    public UpdateRoomResponse update(Long userId, Long roomId, UpdateRoomRequest request) {
        if (request.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
        Room room = getOwnedRoom(userId, roomId);

        // 인원은 수정 후의 값 기준으로 검사한다. 보내지 않은 쪽은 지금 값을 쓴다.
        int standardCapacity = request.standardCapacity() != null
                ? request.standardCapacity() : room.getStandard_capacity();
        int maxCapacity = request.maxCapacity() != null
                ? request.maxCapacity() : room.getMax_capacity();
        validateCapacity(standardCapacity, maxCapacity);
        List<Feature> features = request.featureIds() == null ? null : findRoomFeatures(request.featureIds());

        if (request.name() != null) {
            room.setName(request.name().strip());
        }
        if (request.description() != null) {
            room.setDescription(request.description());
        }
        if (request.price() != null) {
            room.setPrice(request.price());
        }
        if (request.grade() != null) {
            room.setGrade(request.grade());
        }
        room.setStandard_capacity(standardCapacity);
        room.setMax_capacity(maxCapacity);
        if (request.extraPersonFee() != null) {
            room.setExtra_person_fee(request.extraPersonFee());
        }
        if (request.isAvailable() != null) {
            room.setAvailable(request.isAvailable());
        }
        // 목록을 보내면 기존 것을 모두 지우고 보낸 목록으로 다시 저장한다. 빈 배열이면 지우기만 한다.
        if (request.imageUrls() != null) {
            roomImageRepository.deleteAllByRoomId(roomId);
            saveImages(room, request.imageUrls());
        }
        if (features != null) {
            roomFeatureRepository.deleteAllByRoomId(roomId);
            saveFeatures(room, features);
        }

        room.setUpdated_at(LocalDateTime.now());
        roomRepository.saveAndFlush(room);

        List<String> imageUrls = roomImageRepository.findUrlsByRoomId(roomId);
        List<FeatureInfo> featureInfos = roomFeatureRepository.findFeaturesByRoomId(roomId)
                .stream().map(FeatureInfo::of).toList();
        return UpdateRoomResponse.of(room, imageUrls, featureInfos);
    }

    // 8.3 객실 삭제 (soft delete). 체크아웃 전인 예약이 있으면 거절한다.
    @Transactional
    public void delete(Long userId, Long roomId) {
        Room room = getOwnedRoom(userId, roomId);
        if (roomRepository.existsActiveReservation(roomId, ACTIVE_RESERVATION_STATUSES, LocalDate.now())) {
            throw new BusinessException(ErrorCode.ROOM_HAS_ACTIVE_RESERVATION);
        }
        room.setDeleted_at(LocalDateTime.now());
    }

    // 삭제되지 않은 객실을 찾고, 그 객실의 숙소가 본인 것인지 확인한다.
    private Room getOwnedRoom(Long userId, Long roomId) {
        Room room = roomRepository.findActiveById(roomId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ROOM_NOT_FOUND));
        checkOwner(room.getAccommodation(), userId);
        return room;
    }

    private void checkOwner(Accommodation accommodation, Long userId) {
        if (!accommodation.getUser().getId().equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_ACCOMMODATION_OWNER);
        }
    }

    // 최대 인원은 기준 인원 이상이어야 한다.
    private void validateCapacity(int standardCapacity, int maxCapacity) {
        if (maxCapacity < standardCapacity) {
            throw new BusinessException(ErrorCode.INVALID_CAPACITY);
        }
    }

    // 보낸 id 가 모두 존재하고 대상이 ROOM 인 편의시설인지 확인한다. 중복 id 는 한 번만 센다.
    private List<Feature> findRoomFeatures(List<Long> featureIds) {
        if (featureIds == null || featureIds.isEmpty()) {
            return List.of();
        }
        List<Long> distinctIds = featureIds.stream().distinct().toList();
        List<Feature> features = featureRepository.findAllById(distinctIds);
        boolean allRoomFeatures = features.size() == distinctIds.size()
                && features.stream().allMatch(feature -> feature.getFeatureTarget() == FeatureTarget.ROOM);
        if (!allRoomFeatures) {
            throw new BusinessException(ErrorCode.INVALID_FEATURE);
        }
        return features;
    }

    // 이미지는 보낸 순서대로 저장한다. 첫 번째가 대표 이미지다.
    private void saveImages(Room room, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) {
            return;
        }
        List<RoomImage> images = new ArrayList<>();
        for (String imageUrl : imageUrls) {
            RoomImage image = new RoomImage();
            image.setRoom(room);
            image.setUrl(imageUrl);
            images.add(image);
        }
        roomImageRepository.saveAll(images);
    }

    private void saveFeatures(Room room, List<Feature> features) {
        if (features.isEmpty()) {
            return;
        }
        List<RoomFeature> roomFeatures = new ArrayList<>();
        for (Feature feature : features) {
            // 주의: RoomFeatureId 생성자 인자 순서가 (feature_id, room_id) 이다.
            RoomFeatureId id = new RoomFeatureId(feature.getId(), room.getId());
            roomFeatures.add(new RoomFeature(id, room, feature));
        }
        roomFeatureRepository.saveAll(roomFeatures);
    }
}
