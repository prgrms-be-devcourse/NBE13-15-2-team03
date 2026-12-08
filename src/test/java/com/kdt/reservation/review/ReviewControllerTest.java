package com.kdt.reservation.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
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

import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.review.dto.CreateReviewRequest;
import com.kdt.reservation.review.dto.CreateReviewResponse;
import com.kdt.reservation.review.dto.MyReviewResponse;
import com.kdt.reservation.review.dto.UpdateReviewRequest;
import com.kdt.reservation.review.dto.UpdateReviewResponse;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

// ReviewController 테스트 (리뷰 작성, 내 리뷰 목록, 리뷰 수정, 리뷰 삭제)
@WebMvcTest(ReviewController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReviewControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReviewService reviewService;

    private static final UsernamePasswordAuthenticationToken LOGIN_USER_1 =
            new UsernamePasswordAuthenticationToken(1L, null, List.of(new SimpleGrantedAuthority("ROLE_GUEST")));

    private static final String VALID_BODY = """
            {
              "reservationId": 501,
              "rating": 5,
              "title": "바다가 바로 보여요",
              "body": "방이 깨끗하고\\n직원분들이 친절했습니다.",
              "imageUrls": ["/images/2026/12/8f3a1c.jpg", "/images/2026/12/9b2d4e.jpg"]
            }
            """;

    @BeforeEach
    void setUpLogin() {
        SecurityContextHolder.getContext().setAuthentication(LOGIN_USER_1);
    }

    @AfterEach
    void clearLogin() {
        SecurityContextHolder.clearContext();
    }

    private ResultActions postReview(String body) throws Exception {
        return mockMvc.perform(post("/api/reviews")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void expectInvalidInput(String body, String field) throws Exception {
        postReview(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(reviewService, never()).createReview(any(), any());
    }

    @Test
    @DisplayName("리뷰 작성 성공 시 201과 reviewId를 돌려준다")
    void createReview_success() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(77L));

        postReview(VALID_BODY)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(201))
                .andExpect(jsonPath("$.data.reviewId").value(77));

        ArgumentCaptor<CreateReviewRequest> captor = ArgumentCaptor.forClass(CreateReviewRequest.class);
        verify(reviewService).createReview(eq(1L), captor.capture());
        CreateReviewRequest request = captor.getValue();
        assertThat(request.reservationId()).isEqualTo(501L);
        assertThat(request.rating()).isEqualTo(5);
        assertThat(request.title()).isEqualTo("바다가 바로 보여요");
        assertThat(request.body()).isEqualTo("방이 깨끗하고\n직원분들이 친절했습니다.");
        assertThat(request.imageUrls())
                .containsExactly("/images/2026/12/8f3a1c.jpg", "/images/2026/12/9b2d4e.jpg");
    }

    @Test
    @DisplayName("title, body, imageUrls를 보내지 않아도 201을 돌려준다")
    void createReview_optionalFieldsOmitted() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(78L));

        postReview("""
                { "reservationId": 501, "rating": 3 }
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.reviewId").value(78));

        ArgumentCaptor<CreateReviewRequest> captor = ArgumentCaptor.forClass(CreateReviewRequest.class);
        verify(reviewService).createReview(eq(1L), captor.capture());
        assertThat(captor.getValue().title()).isNull();
        assertThat(captor.getValue().body()).isNull();
        assertThat(captor.getValue().imageUrls()).isNull();
    }

    @Test
    @DisplayName("imageUrls가 빈 배열이어도 201을 돌려준다")
    void createReview_emptyImageUrls() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(79L));

        postReview("""
                { "reservationId": 501, "rating": 3, "imageUrls": [] }
                """)
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("reservationId가 없으면 400 INVALID_INPUT을 돌려준다")
    void createReview_missingReservationId() throws Exception {
        expectInvalidInput("""
                { "rating": 5 }
                """, "reservationId");
    }

    @Test
    @DisplayName("rating이 없으면 400 INVALID_INPUT을 돌려준다")
    void createReview_missingRating() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501 }
                """, "rating");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "6", "-1", "null"})
    @DisplayName("rating이 1~5 밖이거나 null이면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingOutOfRange(String rating) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": %s }
                """.formatted(rating), "rating");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"abc\"", "true"})
    @DisplayName("rating이 정수로 바꿀 수 없는 값이면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingNotInteger(String rating) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": %s }
                """.formatted(rating), "rating");
    }

    @Test
    @DisplayName("rating이 int 범위를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_ratingOverflow() throws Exception {
        postReview("""
                { "reservationId": 501, "rating": 99999999999 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).createReview(any(), any());
    }

    @ParameterizedTest
    @CsvSource(value = {"title|''", "title|'   '", "title|'\\n\\t'", "body|''", "body|'   '", "body|'\\n\\n'"},
            delimiter = '|')
    @DisplayName("title이나 body가 빈 문자열이거나 공백뿐이면 400 INVALID_INPUT을 돌려준다")
    void createReview_blankText(String field, String value) throws Exception {
        postReview("""
                { "reservationId": 501, "rating": 5, "%s": "%s" }
                """.formatted(field, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].reason").value("공백만 입력할 수 없습니다."));

        verify(reviewService, never()).createReview(any(), any());
    }

    @Test
    @DisplayName("title이 100자면 201을 돌려준다")
    void createReview_titleMaxLength() throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willReturn(new CreateReviewResponse(80L));

        postReview("""
                { "reservationId": 501, "rating": 5, "title": "%s" }
                """.formatted("가".repeat(100)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("title이 100자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_titleTooLong() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "title": "%s" }
                """.formatted("가".repeat(101)), "title");
    }

    @Test
    @DisplayName("body가 2000자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_bodyTooLong() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "body": "%s" }
                """.formatted("가".repeat(2001)), "body");
    }

    @Test
    @DisplayName("imageUrls가 5개를 넘으면 400 INVALID_INPUT을 돌려준다")
    void createReview_tooManyImages() throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "imageUrls": ["/1", "/2", "/3", "/4", "/5", "/6"] }
                """, "imageUrls");
    }

    @ParameterizedTest
    @ValueSource(strings = {"\"\"", "\"   \"", "null"})
    @DisplayName("imageUrls에 빈 값이 있으면 400 INVALID_INPUT을 돌려준다")
    void createReview_blankImageUrl(String url) throws Exception {
        expectInvalidInput("""
                { "reservationId": 501, "rating": 5, "imageUrls": ["/1", %s] }
                """.formatted(url), "imageUrls[1]");
    }

    @Test
    @DisplayName("요청 본문이 JSON이 아니면 400 INVALID_INPUT을 돌려준다")
    void createReview_malformedJson() throws Exception {
        postReview("{ \"reservationId\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).createReview(any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "REVIEW_NOT_ALLOWED, 400",
            "UNAUTHORIZED, 401",
            "RESERVATION_ACCESS_DENIED, 403",
            "RESERVATION_NOT_FOUND, 404",
            "REVIEW_ALREADY_EXISTS, 409"
    })
    @DisplayName("서비스가 던진 예외를 명세의 상태 코드와 에러 코드로 돌려준다")
    void createReview_businessErrors(ErrorCode errorCode, int expectedStatus) throws Exception {
        given(reviewService.createReview(eq(1L), any(CreateReviewRequest.class)))
                .willThrow(new BusinessException(errorCode));

        postReview(VALID_BODY)
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(errorCode.name()));
    }

    @Test
    @DisplayName("내 리뷰 목록 조회 성공 시 200과 페이지 응답을 돌려준다")
    void getMyReviews_success() throws Exception {
        Page<MyReviewResponse> page = new PageImpl<>(
                List.of(
                        new MyReviewResponse(77L, 501L, new MyReviewResponse.AccommodationSummary(12L, "해운대 오션뷰 호텔"),
                                5, "바다가 바로 보여요", "방이 깨끗했습니다.", List.of("/a.jpg", "/b.jpg"),
                                LocalDateTime.of(2026, 12, 1, 15, 3, 7)),
                        new MyReviewResponse(70L, 480L, new MyReviewResponse.AccommodationSummary(8L, "제주 돌담집"),
                                3, null, null, List.of(),
                                LocalDateTime.of(2026, 11, 20, 9, 30, 15))),
                PageRequest.of(0, 20), 2);
        given(reviewService.getMyReviews(eq(1L), any(Pageable.class))).willReturn(page);

        mockMvc.perform(get("/api/reviews/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.content[0].length()").value(8))
                .andExpect(jsonPath("$.data.content[0].reviewId").value(77))
                .andExpect(jsonPath("$.data.content[0].reservationId").value(501))
                .andExpect(jsonPath("$.data.content[0].accommodation.accommodationId").value(12))
                .andExpect(jsonPath("$.data.content[0].accommodation.name").value("해운대 오션뷰 호텔"))
                .andExpect(jsonPath("$.data.content[0].rating").value(5))
                .andExpect(jsonPath("$.data.content[0].title").value("바다가 바로 보여요"))
                .andExpect(jsonPath("$.data.content[0].body").value("방이 깨끗했습니다."))
                .andExpect(jsonPath("$.data.content[0].imageUrls[0]").value("/a.jpg"))
                .andExpect(jsonPath("$.data.content[0].imageUrls[1]").value("/b.jpg"))
                .andExpect(jsonPath("$.data.content[0].createdAt").value("2026-12-01T15:03:07"))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(20))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(1))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    @DisplayName("제목·본문이 없는 리뷰는 null로, 이미지가 없는 리뷰는 빈 배열로 돌려준다")
    void getMyReviews_nullTextAndEmptyImages() throws Exception {
        Page<MyReviewResponse> page = new PageImpl<>(
                List.of(new MyReviewResponse(70L, 480L, new MyReviewResponse.AccommodationSummary(8L, "제주 돌담집"),
                        3, null, null, List.of(), LocalDateTime.of(2026, 11, 20, 9, 30, 15))),
                PageRequest.of(0, 20), 1);
        given(reviewService.getMyReviews(eq(1L), any(Pageable.class))).willReturn(page);

        mockMvc.perform(get("/api/reviews/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].title").value(nullValue()))
                .andExpect(jsonPath("$.data.content[0].body").value(nullValue()))
                .andExpect(jsonPath("$.data.content[0].imageUrls").isArray())
                .andExpect(jsonPath("$.data.content[0].imageUrls.length()").value(0));
    }

    @Test
    @DisplayName("쓴 리뷰가 없으면 200과 빈 목록을 돌려준다")
    void getMyReviews_empty() throws Exception {
        given(reviewService.getMyReviews(eq(1L), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        mockMvc.perform(get("/api/reviews/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(0))
                .andExpect(jsonPath("$.data.totalElements").value(0))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    @DisplayName("page와 size를 보내면 그 값으로 서비스를 호출한다")
    void getMyReviews_pageParams() throws Exception {
        given(reviewService.getMyReviews(eq(1L), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        mockMvc.perform(get("/api/reviews/me").param("page", "2").param("size", "5"))
                .andExpect(status().isOk());

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewService).getMyReviews(eq(1L), captor.capture());
        assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
        assertThat(captor.getValue().getPageSize()).isEqualTo(5);
    }

    @Test
    @DisplayName("내 리뷰 목록 조회 시 토큰 속 회원이 없거나 탈퇴했으면 401을 돌려준다")
    void getMyReviews_userNotFound() throws Exception {
        given(reviewService.getMyReviews(eq(1L), any(Pageable.class)))
                .willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        mockMvc.perform(get("/api/reviews/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("리뷰 삭제 성공 시 200을 돌려주고 data는 없다")
    void deleteReview_success() throws Exception {
        mockMvc.perform(delete("/api/reviews/77"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data").value(nullValue()));

        verify(reviewService).deleteReview(1L, 77L);
    }

    @ParameterizedTest
    @CsvSource({
            "UNAUTHORIZED, 401",
            "NOT_REVIEW_AUTHOR, 403",
            "REVIEW_NOT_FOUND, 404"
    })
    @DisplayName("리뷰 삭제 시 서비스가 던진 예외를 명세의 상태 코드와 에러 코드로 돌려준다")
    void deleteReview_businessErrors(ErrorCode errorCode, int expectedStatus) throws Exception {
        willThrow(new BusinessException(errorCode)).given(reviewService).deleteReview(1L, 77L);

        mockMvc.perform(delete("/api/reviews/77"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(errorCode.name()));
    }

    @Test
    @DisplayName("리뷰 삭제 시 리뷰 ID가 숫자가 아니면 400 INVALID_INPUT을 돌려준다")
    void deleteReview_invalidId() throws Exception {
        mockMvc.perform(delete("/api/reviews/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).deleteReview(any(), any());
    }

    private static final UpdateReviewResponse UPDATED = new UpdateReviewResponse(
            77L, 501L, new UpdateReviewResponse.AccommodationSummary(12L, "해운대 오션뷰 호텔"),
            4, "다시 가고 싶어요", "조식이 맛있었습니다.", List.of("/c.jpg"),
            LocalDateTime.of(2026, 12, 1, 15, 3, 7), LocalDateTime.of(2026, 12, 5, 10, 20, 30));

    private ResultActions patchReview(String id, String body) throws Exception {
        return mockMvc.perform(patch("/api/reviews/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private void expectInvalidUpdate(String body, String field) throws Exception {
        patchReview("77", body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field));

        verify(reviewService, never()).updateReview(any(), any(), any());
    }

    @Test
    @DisplayName("리뷰 수정 성공 시 200과 수정된 리뷰를 돌려준다")
    void updateReview_success() throws Exception {
        given(reviewService.updateReview(eq(1L), eq(77L), any(UpdateReviewRequest.class))).willReturn(UPDATED);

        patchReview("77", """
                { "rating": 4, "title": "다시 가고 싶어요", "body": "조식이 맛있었습니다.", "imageUrls": ["/c.jpg"] }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(200))
                .andExpect(jsonPath("$.data.length()").value(9))
                .andExpect(jsonPath("$.data.reviewId").value(77))
                .andExpect(jsonPath("$.data.reservationId").value(501))
                .andExpect(jsonPath("$.data.accommodation.accommodationId").value(12))
                .andExpect(jsonPath("$.data.accommodation.name").value("해운대 오션뷰 호텔"))
                .andExpect(jsonPath("$.data.rating").value(4))
                .andExpect(jsonPath("$.data.title").value("다시 가고 싶어요"))
                .andExpect(jsonPath("$.data.body").value("조식이 맛있었습니다."))
                .andExpect(jsonPath("$.data.imageUrls[0]").value("/c.jpg"))
                .andExpect(jsonPath("$.data.createdAt").value("2026-12-01T15:03:07"))
                .andExpect(jsonPath("$.data.updatedAt").value("2026-12-05T10:20:30"));

        ArgumentCaptor<UpdateReviewRequest> captor = ArgumentCaptor.forClass(UpdateReviewRequest.class);
        verify(reviewService).updateReview(eq(1L), eq(77L), captor.capture());
        assertThat(captor.getValue())
                .isEqualTo(new UpdateReviewRequest(4, "다시 가고 싶어요", "조식이 맛있었습니다.", List.of("/c.jpg")));
    }

    @Test
    @DisplayName("리뷰 수정 시 보내지 않은 필드는 null로 서비스에 전달한다")
    void updateReview_partial() throws Exception {
        given(reviewService.updateReview(eq(1L), eq(77L), any(UpdateReviewRequest.class))).willReturn(UPDATED);

        patchReview("77", """
                { "rating": 4 }
                """)
                .andExpect(status().isOk());

        ArgumentCaptor<UpdateReviewRequest> captor = ArgumentCaptor.forClass(UpdateReviewRequest.class);
        verify(reviewService).updateReview(eq(1L), eq(77L), captor.capture());
        assertThat(captor.getValue()).isEqualTo(new UpdateReviewRequest(4, null, null, null));
        assertThat(captor.getValue().isEmpty()).isFalse();
    }

    @Test
    @DisplayName("리뷰 수정 시 imageUrls가 빈 배열이면 빈 목록으로 서비스에 전달한다")
    void updateReview_emptyImageUrls() throws Exception {
        given(reviewService.updateReview(eq(1L), eq(77L), any(UpdateReviewRequest.class))).willReturn(UPDATED);

        patchReview("77", """
                { "imageUrls": [] }
                """)
                .andExpect(status().isOk());

        ArgumentCaptor<UpdateReviewRequest> captor = ArgumentCaptor.forClass(UpdateReviewRequest.class);
        verify(reviewService).updateReview(eq(1L), eq(77L), captor.capture());
        assertThat(captor.getValue().imageUrls()).isEmpty();
        assertThat(captor.getValue().isEmpty()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "6", "\"abc\""})
    @DisplayName("리뷰 수정 시 rating이 1~5 밖이거나 정수가 아니면 400 INVALID_INPUT을 돌려준다")
    void updateReview_invalidRating(String rating) throws Exception {
        expectInvalidUpdate("""
                { "rating": %s }
                """.formatted(rating), "rating");
    }

    @ParameterizedTest
    @CsvSource(value = {"title|''", "title|'   '", "body|''", "body|'\\n\\n'"}, delimiter = '|')
    @DisplayName("리뷰 수정 시 title이나 body가 빈 문자열이거나 공백뿐이면 400 INVALID_INPUT을 돌려준다")
    void updateReview_blankText(String field, String value) throws Exception {
        patchReview("77", """
                { "%s": "%s" }
                """.formatted(field, value))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.errors[0].field").value(field))
                .andExpect(jsonPath("$.errors[0].reason").value("공백만 입력할 수 없습니다."));

        verify(reviewService, never()).updateReview(any(), any(), any());
    }

    @Test
    @DisplayName("리뷰 수정 시 title이 100자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void updateReview_titleTooLong() throws Exception {
        expectInvalidUpdate("""
                { "title": "%s" }
                """.formatted("가".repeat(101)), "title");
    }

    @Test
    @DisplayName("리뷰 수정 시 body가 2000자를 넘으면 400 INVALID_INPUT을 돌려준다")
    void updateReview_bodyTooLong() throws Exception {
        expectInvalidUpdate("""
                { "body": "%s" }
                """.formatted("가".repeat(2001)), "body");
    }

    @Test
    @DisplayName("리뷰 수정 시 imageUrls가 5개를 넘으면 400 INVALID_INPUT을 돌려준다")
    void updateReview_tooManyImages() throws Exception {
        expectInvalidUpdate("""
                { "imageUrls": ["/1", "/2", "/3", "/4", "/5", "/6"] }
                """, "imageUrls");
    }

    @Test
    @DisplayName("리뷰 수정 시 imageUrls에 빈 값이 있으면 400 INVALID_INPUT을 돌려준다")
    void updateReview_blankImageUrl() throws Exception {
        expectInvalidUpdate("""
                { "imageUrls": ["/1", "  "] }
                """, "imageUrls[1]");
    }

    @Test
    @DisplayName("리뷰 수정 시 리뷰 ID가 숫자가 아니면 400 INVALID_INPUT을 돌려준다")
    void updateReview_invalidId() throws Exception {
        patchReview("abc", """
                { "rating": 4 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("INVALID_INPUT"));

        verify(reviewService, never()).updateReview(any(), any(), any());
    }

    @ParameterizedTest
    @CsvSource({
            "INVALID_INPUT, 400",
            "UNAUTHORIZED, 401",
            "NOT_REVIEW_AUTHOR, 403",
            "REVIEW_NOT_FOUND, 404"
    })
    @DisplayName("리뷰 수정 시 서비스가 던진 예외를 명세의 상태 코드와 에러 코드로 돌려준다")
    void updateReview_businessErrors(ErrorCode errorCode, int expectedStatus) throws Exception {
        given(reviewService.updateReview(eq(1L), eq(77L), any(UpdateReviewRequest.class)))
                .willThrow(new BusinessException(errorCode));

        patchReview("77", "{}")
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.error").value(errorCode.name()));
    }
}
