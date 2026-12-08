package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.AccommodationDetailResponse.FeatureInfo;
import com.kdt.reservation.accommodation.dto.CreateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.CreateAccommodationResponse;
import com.kdt.reservation.accommodation.dto.MyAccommodationResponse;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationRequest;
import com.kdt.reservation.accommodation.dto.UpdateAccommodationResponse;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.config.JacksonConfig;
import com.kdt.reservation.config.PageableConfig;
import com.kdt.reservation.feature.FeatureCategory;
import com.kdt.reservation.review.ReviewService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// AccommodationController 테스트 (숙소 관리: 내 목록·등록·수정·삭제, api-spec 7절)
// 시큐리티 필터를 껐으므로(addFilters = false) 로그인한 호스트를 테스트가 직접 넣는다.
@WebMvcTest(AccommodationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({JacksonConfig.class, PageableConfig.class})
class AccommodationManageControllerTest {

    private static final Long HOST_ID = 7L;
    private static final UsernamePasswordAuthenticationToken LOGIN_HOST =
            new UsernamePasswordAuthenticationToken(HOST_ID, null, List.of(new SimpleGrantedAuthority("ROLE_HOST")));

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccommodationService accommodationService;

    @MockitoBean
    private ReviewService reviewService;

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_HOST);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("내 숙소 목록 조회 성공 시 200과 숙소 페이지를 돌려준다")
    void getMyList_success() throws Exception {
        MyAccommodationResponse item = new MyAccommodationResponse(
                12L, "해운대 오션뷰 호텔", AccommodationType.HOTEL, "BUSAN", "부산 해운대구 해운대해변로 100",
                "/images/2026/11/a1b2c3.jpg", 4, LocalDateTime.of(2026, 11, 25, 10, 30, 0));
        Page<MyAccommodationResponse> page = new PageImpl<>(List.of(item), PageRequest.of(0, 20), 1);
        given(accommodationService.getMyList(eq(HOST_ID), any())).willReturn(page);

        mockMvc.perform(get("/api/accommodations/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].accommodationId").value(12))
                .andExpect(jsonPath("$.data.content[0].name").value("해운대 오션뷰 호텔"))
                .andExpect(jsonPath("$.data.content[0].type").value("HOTEL"))
                .andExpect(jsonPath("$.data.content[0].region").value("BUSAN"))
                .andExpect(jsonPath("$.data.content[0].address").value("부산 해운대구 해운대해변로 100"))
                .andExpect(jsonPath("$.data.content[0].thumbnailUrl").value("/images/2026/11/a1b2c3.jpg"))
                .andExpect(jsonPath("$.data.content[0].roomCount").value(4))
                .andExpect(jsonPath("$.data.content[0].createdAt").value("2026-11-25T10:30:00"))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    // 요청 본문이 그대로 서비스에 전달되고, 호스트는 토큰의 회원으로 넘어가는지 확인
    @Test
    @DisplayName("숙소 등록 성공 시 201과 새 숙소 id를 돌려준다")
    void create_success() throws Exception {
        given(accommodationService.create(eq(HOST_ID), any())).willReturn(new CreateAccommodationResponse(12L));

        mockMvc.perform(post("/api/accommodations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "해운대 오션뷰 호텔",
                                  "description": "해변까지 걸어서 3분 거리입니다.",
                                  "type": "HOTEL",
                                  "region": "BUSAN",
                                  "address": "부산 해운대구 해운대해변로 100",
                                  "addressDetail": "본관",
                                  "imageUrls": ["/images/2026/11/a1b2c3.jpg", "/images/2026/11/d4e5f6.jpg"],
                                  "featureIds": [1, 2]
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.accommodationId").value(12));

        verify(accommodationService).create(HOST_ID, new CreateAccommodationRequest(
                "해운대 오션뷰 호텔", "해변까지 걸어서 3분 거리입니다.", AccommodationType.HOTEL, Region.BUSAN,
                "부산 해운대구 해운대해변로 100", "본관",
                List.of("/images/2026/11/a1b2c3.jpg", "/images/2026/11/d4e5f6.jpg"), List.of(1L, 2L)));
    }

    @Test
    @DisplayName("필수 값 name이 없으면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void create_missingName() throws Exception {
        mockMvc.perform(post("/api/accommodations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "HOTEL",
                                  "region": "BUSAN",
                                  "address": "부산 해운대구 해운대해변로 100",
                                  "addressDetail": "본관"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        verify(accommodationService, never()).create(any(), any());
    }

    // 지역은 정의된 코드만 받는다 (한글 지역명은 거절)
    @Test
    @DisplayName("region 값이 정의된 지역이 아니면 400 INVALID_INPUT을 돌려준다")
    void create_invalidRegion() throws Exception {
        mockMvc.perform(post("/api/accommodations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "해운대 오션뷰 호텔",
                                  "type": "HOTEL",
                                  "region": "부산",
                                  "address": "부산 해운대구 해운대해변로 100",
                                  "addressDetail": "본관"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(accommodationService, never()).create(any(), any());
    }

    // 보낸 필드만 값이 들어가고 나머지는 null 로 서비스에 전달되는지 확인
    @Test
    @DisplayName("숙소 수정 성공 시 200과 수정된 숙소 정보를 돌려준다")
    void update_success() throws Exception {
        UpdateAccommodationResponse response = new UpdateAccommodationResponse(
                12L, "해운대 오션뷰 호텔 신관", "2026년 12월 리모델링을 마쳤습니다.", AccommodationType.HOTEL, "BUSAN",
                "부산 해운대구 해운대해변로 100", "본관",
                List.of("/images/2026/11/a1b2c3.jpg"),
                List.of(new FeatureInfo(1L, "PARKING", "주차장", FeatureCategory.FACILITY)),
                LocalDateTime.of(2026, 11, 27, 9, 0, 0));
        given(accommodationService.update(eq(HOST_ID), eq(12L), any())).willReturn(response);

        mockMvc.perform(patch("/api/accommodations/{id}", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "해운대 오션뷰 호텔 신관",
                                  "description": "2026년 12월 리모델링을 마쳤습니다."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.accommodationId").value(12))
                .andExpect(jsonPath("$.data.name").value("해운대 오션뷰 호텔 신관"))
                .andExpect(jsonPath("$.data.description").value("2026년 12월 리모델링을 마쳤습니다."))
                .andExpect(jsonPath("$.data.type").value("HOTEL"))
                .andExpect(jsonPath("$.data.region").value("BUSAN"))
                .andExpect(jsonPath("$.data.addressDetail").value("본관"))
                .andExpect(jsonPath("$.data.imageUrls[0]").value("/images/2026/11/a1b2c3.jpg"))
                .andExpect(jsonPath("$.data.features[0].featureId").value(1))
                .andExpect(jsonPath("$.data.features[0].code").value("PARKING"))
                .andExpect(jsonPath("$.data.updatedAt").value("2026-11-27T09:00:00"));

        verify(accommodationService).update(HOST_ID, 12L, new UpdateAccommodationRequest(
                "해운대 오션뷰 호텔 신관", "2026년 12월 리모델링을 마쳤습니다.", null, null, null, null, null, null));
    }

    @Test
    @DisplayName("수정할 name이 공백뿐이면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void update_blankName() throws Exception {
        mockMvc.perform(patch("/api/accommodations/{id}", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "   " }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("name"));

        verify(accommodationService, never()).update(any(), any(), any());
    }

    @Test
    @DisplayName("남의 숙소를 수정하려 하면 403 NOT_ACCOMMODATION_OWNER를 돌려준다")
    void update_notOwner() throws Exception {
        given(accommodationService.update(eq(HOST_ID), eq(12L), any()))
                .willThrow(new BusinessException(ErrorCode.NOT_ACCOMMODATION_OWNER));

        mockMvc.perform(patch("/api/accommodations/{id}", 12)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "name": "이름 바꾸기" }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("NOT_ACCOMMODATION_OWNER"));
    }

    @Test
    @DisplayName("숙소 삭제 성공 시 200을 돌려준다")
    void delete_success() throws Exception {
        mockMvc.perform(delete("/api/accommodations/{id}", 12))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200));

        verify(accommodationService).delete(HOST_ID, 12L);
    }

    @Test
    @DisplayName("체크아웃 전 예약이 있으면 409 ACCOMMODATION_HAS_ACTIVE_RESERVATION을 돌려준다")
    void delete_hasActiveReservation() throws Exception {
        willThrow(new BusinessException(ErrorCode.ACCOMMODATION_HAS_ACTIVE_RESERVATION))
                .given(accommodationService).delete(HOST_ID, 12L);

        mockMvc.perform(delete("/api/accommodations/{id}", 12))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("ACCOMMODATION_HAS_ACTIVE_RESERVATION"));
    }
}
