package com.kdt.reservation.room;

import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.config.JacksonConfig;
import com.kdt.reservation.feature.FeatureCategory;
import com.kdt.reservation.room.dto.CreateRoomRequest;
import com.kdt.reservation.room.dto.CreateRoomResponse;
import com.kdt.reservation.room.dto.UpdateRoomRequest;
import com.kdt.reservation.room.dto.UpdateRoomResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// RoomController 테스트 (객실 관리: 등록·수정·삭제, api-spec 8절)
// 시큐리티 필터를 껐으므로(addFilters = false) 로그인한 호스트를 테스트가 직접 넣는다.
@WebMvcTest(RoomController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(JacksonConfig.class)
class RoomControllerTest {

    private static final Long HOST_ID = 7L;
    private static final UsernamePasswordAuthenticationToken LOGIN_HOST =
            new UsernamePasswordAuthenticationToken(HOST_ID, null, List.of(new SimpleGrantedAuthority("ROLE_HOST")));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomService roomService;

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_HOST);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    // 요청 본문이 그대로 서비스에 전달되고, 보내지 않은 isAvailable 은 null 로 넘어가는지 확인
    @Test
    @DisplayName("객실 등록 성공 시 201과 새 객실 id를 돌려준다")
    void create_success() throws Exception {
        given(roomService.create(eq(HOST_ID), eq(12L), any())).willReturn(new CreateRoomResponse(101L));

        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "디럭스 더블",
                                  "description": "오션뷰, 더블 침대 1개",
                                  "price": 120000,
                                  "grade": "DELUXE",
                                  "standardCapacity": 2,
                                  "maxCapacity": 3,
                                  "extraPersonFee": 20000,
                                  "imageUrls": ["/images/2026/11/r101a.jpg"],
                                  "featureIds": [21]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.roomId").value(101));

        verify(roomService).create(HOST_ID, 12L, new CreateRoomRequest(
                "디럭스 더블", "오션뷰, 더블 침대 1개", 120000, RoomGrade.DELUXE, 2, 3, 20000, null,
                List.of("/images/2026/11/r101a.jpg"), List.of(21L)));
    }

    @Test
    @DisplayName("필수 값 name이 없으면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void create_missingName() throws Exception {
        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "price": 120000,
                                  "grade": "DELUXE",
                                  "standardCapacity": 2,
                                  "maxCapacity": 3
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        verify(roomService, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("가격이 음수면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void create_negativePrice() throws Exception {
        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "디럭스 더블",
                                  "price": -1,
                                  "grade": "DELUXE",
                                  "standardCapacity": 2,
                                  "maxCapacity": 3
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("price"));

        verify(roomService, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("grade 값이 정의된 등급이 아니면 400 INVALID_INPUT을 돌려준다")
    void create_invalidGrade() throws Exception {
        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "디럭스 더블",
                                  "price": 120000,
                                  "grade": "VIP",
                                  "standardCapacity": 2,
                                  "maxCapacity": 3
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(roomService, never()).create(any(), any(), any());
    }

    @Test
    @DisplayName("최대 인원이 기준 인원보다 작으면 400 INVALID_CAPACITY를 돌려준다")
    void create_invalidCapacity() throws Exception {
        given(roomService.create(eq(HOST_ID), eq(12L), any()))
                .willThrow(new BusinessException(ErrorCode.INVALID_CAPACITY));

        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "디럭스 더블",
                                  "price": 120000,
                                  "grade": "DELUXE",
                                  "standardCapacity": 3,
                                  "maxCapacity": 2
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_CAPACITY"));
    }

    @Test
    @DisplayName("남의 숙소에 객실을 등록하려 하면 403 NOT_ACCOMMODATION_OWNER를 돌려준다")
    void create_notOwner() throws Exception {
        given(roomService.create(eq(HOST_ID), eq(12L), any()))
                .willThrow(new BusinessException(ErrorCode.NOT_ACCOMMODATION_OWNER));

        mockMvc.perform(post("/api/accommodations/{id}/rooms", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "디럭스 더블",
                                  "price": 120000,
                                  "grade": "DELUXE",
                                  "standardCapacity": 2,
                                  "maxCapacity": 3
                                }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("NOT_ACCOMMODATION_OWNER"));
    }

    // 보낸 필드만 값이 들어가고 나머지는 null 로 서비스에 전달되는지 확인 (판매 중지 요청)
    @Test
    @DisplayName("객실 수정 성공 시 200과 수정된 객실 정보를 돌려준다")
    void update_success() throws Exception {
        UpdateRoomResponse response = new UpdateRoomResponse(
                101L, 12L, "디럭스 더블", "오션뷰, 더블 침대 1개", 135000, RoomGrade.DELUXE, 2, 3, 20000, false,
                List.of("/images/2026/11/r101a.jpg"),
                List.of(new FeatureInfo(21L, "BATHTUB", "욕조", FeatureCategory.FACILITY)),
                LocalDateTime.of(2026, 11, 27, 9, 10, 0));
        given(roomService.update(eq(HOST_ID), eq(101L), any())).willReturn(response);

        mockMvc.perform(patch("/api/rooms/{roomId}", 101)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "price": 135000,
                                  "isAvailable": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.roomId").value(101))
                .andExpect(jsonPath("$.data.accommodationId").value(12))
                .andExpect(jsonPath("$.data.name").value("디럭스 더블"))
                .andExpect(jsonPath("$.data.price").value(135000))
                .andExpect(jsonPath("$.data.grade").value("DELUXE"))
                .andExpect(jsonPath("$.data.standardCapacity").value(2))
                .andExpect(jsonPath("$.data.maxCapacity").value(3))
                .andExpect(jsonPath("$.data.extraPersonFee").value(20000))
                .andExpect(jsonPath("$.data.isAvailable").value(false))
                .andExpect(jsonPath("$.data.imageUrls[0]").value("/images/2026/11/r101a.jpg"))
                .andExpect(jsonPath("$.data.features[0].featureId").value(21))
                .andExpect(jsonPath("$.data.features[0].code").value("BATHTUB"))
                .andExpect(jsonPath("$.data.updatedAt").value("2026-11-27T09:10:00"));

        verify(roomService).update(HOST_ID, 101L, new UpdateRoomRequest(
                null, null, 135000, null, null, null, null, false, null, null));
    }

    @Test
    @DisplayName("수정할 name이 공백뿐이면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void update_blankName() throws Exception {
        mockMvc.perform(patch("/api/rooms/{roomId}", 101)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        verify(roomService, never()).update(any(), any(), any());
    }

    @Test
    @DisplayName("없거나 삭제된 객실을 수정하려 하면 404 ROOM_NOT_FOUND를 돌려준다")
    void update_notFound() throws Exception {
        given(roomService.update(eq(HOST_ID), eq(101L), any()))
                .willThrow(new BusinessException(ErrorCode.ROOM_NOT_FOUND));

        mockMvc.perform(patch("/api/rooms/{roomId}", 101)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "price": 135000 }
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("ROOM_NOT_FOUND"));
    }

    @Test
    @DisplayName("객실 삭제 성공 시 200을 돌려준다")
    void delete_success() throws Exception {
        mockMvc.perform(delete("/api/rooms/{roomId}", 101))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));

        verify(roomService).delete(HOST_ID, 101L);
    }

    @Test
    @DisplayName("체크아웃 전 예약이 있으면 409 ROOM_HAS_ACTIVE_RESERVATION을 돌려준다")
    void delete_hasActiveReservation() throws Exception {
        willThrow(new BusinessException(ErrorCode.ROOM_HAS_ACTIVE_RESERVATION))
                .given(roomService).delete(HOST_ID, 101L);

        mockMvc.perform(delete("/api/rooms/{roomId}", 101))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ROOM_HAS_ACTIVE_RESERVATION"));
    }
}
