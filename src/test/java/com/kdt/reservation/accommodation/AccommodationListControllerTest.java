package com.kdt.reservation.accommodation;

import com.kdt.reservation.accommodation.dto.AccommodationSearchCondition;
import com.kdt.reservation.accommodation.dto.AccommodationSummaryResponse;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.config.JacksonConfig;
import com.kdt.reservation.config.PageableConfig;
import com.kdt.reservation.review.ReviewService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// AccommodationController 테스트 (숙소 목록 조회·필터링, api-spec 6.1)
@WebMvcTest(AccommodationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({JacksonConfig.class, PageableConfig.class})
class AccommodationListControllerTest {

    private static final String URL = "/api/accommodations";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccommodationService accommodationService;

    @MockitoBean
    private ReviewService reviewService;

    // 명세 예시와 같은 값을 주면 모든 항목이 명세의 이름으로 나가는지 확인
    @Test
    @DisplayName("목록 조회 성공 시 200과 숙소 페이지를 돌려준다")
    void getList_success() throws Exception {
        AccommodationSummaryResponse hotel = new AccommodationSummaryResponse(
                12L, "해운대 오션뷰 호텔", AccommodationType.HOTEL, "BUSAN", "부산 해운대구 해운대해변로 100",
                "/images/2026/11/a1b2c3.jpg", 89000, 4.5, 37);
        // 이미지와 판매 중인 객실이 없는 숙소: thumbnailUrl, minPrice 가 null 로 나가야 한다
        AccommodationSummaryResponse empty = new AccommodationSummaryResponse(
                13L, "새로 등록한 펜션", AccommodationType.PENSION, "GANGWON", "강원 강릉시 경포로 1",
                null, null, 0.0, 0);
        given(accommodationService.getList(any(), any())).willReturn(page(List.of(hotel, empty), 0, 20, 2));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.content", hasSize(2)))
                .andExpect(jsonPath("$.data.content[0].accommodationId").value(12))
                .andExpect(jsonPath("$.data.content[0].name").value("해운대 오션뷰 호텔"))
                .andExpect(jsonPath("$.data.content[0].type").value("HOTEL"))
                .andExpect(jsonPath("$.data.content[0].region").value("BUSAN"))
                .andExpect(jsonPath("$.data.content[0].address").value("부산 해운대구 해운대해변로 100"))
                .andExpect(jsonPath("$.data.content[0].thumbnailUrl").value("/images/2026/11/a1b2c3.jpg"))
                .andExpect(jsonPath("$.data.content[0].minPrice").value(89000))
                .andExpect(jsonPath("$.data.content[0].averageRating").value(4.5))
                .andExpect(jsonPath("$.data.content[0].reviewCount").value(37))
                .andExpect(jsonPath("$.data.content[1].thumbnailUrl").value(nullValue()))
                .andExpect(jsonPath("$.data.content[1].minPrice").value(nullValue()))
                .andExpect(jsonPath("$.data.content[1].averageRating").value(0.0))
                .andExpect(jsonPath("$.data.content[1].reviewCount").value(0))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    // 쿼리 파라미터를 하나도 안 보냈을 때 명세의 기본값이 서비스로 전달되는지 확인
    @Test
    @DisplayName("파라미터가 없으면 조건 없이 sort LATEST, page 0, size 20으로 조회한다")
    void getList_defaultParams() throws Exception {
        given(accommodationService.getList(any(), any())).willReturn(page(List.of(), 0, 20, 0));

        mockMvc.perform(get(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(0)));

        ArgumentCaptor<AccommodationSearchCondition> conditionCaptor =
                ArgumentCaptor.forClass(AccommodationSearchCondition.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(accommodationService).getList(conditionCaptor.capture(), pageableCaptor.capture());

        assertThat(conditionCaptor.getValue()).isEqualTo(new AccommodationSearchCondition(
                null, null, null, null, null, null, null, null, AccommodationSort.LATEST));
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(0);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(20);
    }

    // 보낸 조건이 타입 변환을 거쳐 그대로 서비스에 전달되는지 확인 (featureIds 는 쉼표로 이어 보낸다)
    @Test
    @DisplayName("조건을 보내면 그 값으로 서비스를 호출한다")
    void getList_withConditions() throws Exception {
        given(accommodationService.getList(any(), any())).willReturn(page(List.of(), 1, 10, 0));

        mockMvc.perform(get(URL)
                        .param("region", "BUSAN")
                        .param("type", "HOTEL")
                        .param("featureIds", "1,2")
                        .param("minPrice", "50000")
                        .param("maxPrice", "200000")
                        .param("guestCount", "2")
                        .param("checkIn", "2026-12-24")
                        .param("checkOut", "2026-12-26")
                        .param("sort", "PRICE_ASC")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk());

        ArgumentCaptor<AccommodationSearchCondition> conditionCaptor =
                ArgumentCaptor.forClass(AccommodationSearchCondition.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(accommodationService).getList(conditionCaptor.capture(), pageableCaptor.capture());

        assertThat(conditionCaptor.getValue()).isEqualTo(new AccommodationSearchCondition(
                "BUSAN", AccommodationType.HOTEL, List.of(1L, 2L), 50000, 200000, 2,
                LocalDate.of(2026, 12, 24), LocalDate.of(2026, 12, 26), AccommodationSort.PRICE_ASC));
        assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(10);
    }

    // 허용되지 않은 enum 값은 컨트롤러 진입 전에 막히는지 확인
    @Test
    @DisplayName("type 값이 올바르지 않으면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void getList_invalidType() throws Exception {
        mockMvc.perform(get(URL).param("type", "VILLA"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("type"));

        verify(accommodationService, never()).getList(any(), any());
    }

    @Test
    @DisplayName("날짜 형식이 올바르지 않으면 400 INVALID_INPUT을 돌려준다")
    void getList_invalidDateFormat() throws Exception {
        mockMvc.perform(get(URL).param("checkIn", "2026/12/24").param("checkOut", "2026-12-26"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value("checkIn"));

        verify(accommodationService, never()).getList(any(), any());
    }

    // 범위 제약(@Min)을 벗어난 값은 서비스까지 가지 않는지 확인
    @Test
    @DisplayName("minPrice가 음수이면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void getList_negativeMinPrice() throws Exception {
        mockMvc.perform(get(URL).param("minPrice", "-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(accommodationService, never()).getList(any(), any());
    }

    @Test
    @DisplayName("guestCount가 1보다 작으면 400 INVALID_INPUT을 돌려주고 서비스를 부르지 않는다")
    void getList_zeroGuestCount() throws Exception {
        mockMvc.perform(get(URL).param("guestCount", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(accommodationService, never()).getList(any(), any());
    }

    // 서비스가 던진 예외가 그 에러 코드의 응답으로 바뀌는지 확인
    @Test
    @DisplayName("서비스가 INVALID_PRICE_RANGE를 던지면 400과 그 에러 코드를 돌려준다")
    void getList_invalidPriceRange() throws Exception {
        given(accommodationService.getList(any(), any()))
                .willThrow(new BusinessException(ErrorCode.INVALID_PRICE_RANGE));

        mockMvc.perform(get(URL).param("minPrice", "200000").param("maxPrice", "100000"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("INVALID_PRICE_RANGE"));
    }

    private Page<AccommodationSummaryResponse> page(List<AccommodationSummaryResponse> content,
                                                    int page, int size, long total) {
        return new PageImpl<>(content, PageRequest.of(page, size), total);
    }
}
