package com.kdt.reservation.review;

import com.kdt.reservation.accommodation.Accommodation;
import com.kdt.reservation.accommodation.AccommodationRepository;
import com.kdt.reservation.common.exception.BusinessException;
import com.kdt.reservation.common.exception.ErrorCode;
import com.kdt.reservation.reservation.Reservation;
import com.kdt.reservation.reservation.ReservationService;
import com.kdt.reservation.reservation.ReservationStatus;
import com.kdt.reservation.review.dto.CreateReviewRequest;
import com.kdt.reservation.review.dto.CreateReviewResponse;
import com.kdt.reservation.review.dto.MyReviewResponse;
import com.kdt.reservation.review.dto.UpdateReviewRequest;
import com.kdt.reservation.review.dto.UpdateReviewResponse;
import com.kdt.reservation.room.Room;
import com.kdt.reservation.user.UserService;
import com.kdt.reservation.user.Users;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

// ReviewService 테스트 (숙소별 리뷰 수·평균 평점 조회, 리뷰 작성, 내 리뷰 목록, 리뷰 수정, 리뷰 삭제)
@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private AccommodationRepository accommodationRepository;

    @Mock
    private UserService userService;

    @Mock
    private ReservationService reservationService;

    @InjectMocks
    private ReviewService reviewService;

    // 리포지토리가 준 집계 결과가 숙소 id를 key로 하는 Map으로 옮겨지는지 확인
    @Test
    @DisplayName("숙소 id 목록으로 조회하면 숙소별 리뷰 수와 평균 평점을 Map으로 돌려준다")
    void getReviewSummaries_success() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(1L, 2L)))
                .willReturn(List.of(new ReviewSummary(1L, 5, 3.4), new ReviewSummary(2L, 2, 4.5)));

        Map<Long, ReviewSummary> summaries = reviewService.getReviewSummaries(List.of(1L, 2L));

        assertThat(summaries).hasSize(2);
        assertThat(summaries.get(1L)).isEqualTo(new ReviewSummary(1L, 5, 3.4));
        assertThat(summaries.get(2L)).isEqualTo(new ReviewSummary(2L, 2, 4.5));
    }

    // 집계 결과에 없는 숙소(리뷰 0건)도 빠지지 않고 0 / 0.0으로 채워지는지 확인
    @Test
    @DisplayName("리뷰가 없는 숙소는 리뷰 수 0, 평균 평점 0.0으로 포함한다")
    void getReviewSummaries_fillsMissingAccommodations() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(1L, 2L, 3L)))
                .willReturn(List.of(new ReviewSummary(2L, 4, 4.0)));

        Map<Long, ReviewSummary> summaries = reviewService.getReviewSummaries(List.of(1L, 2L, 3L));

        assertThat(summaries).containsOnlyKeys(1L, 2L, 3L);
        assertThat(summaries.get(1L)).isEqualTo(new ReviewSummary(1L, 0, 0.0));
        assertThat(summaries.get(2L)).isEqualTo(new ReviewSummary(2L, 4, 4.0));
        assertThat(summaries.get(3L)).isEqualTo(new ReviewSummary(3L, 0, 0.0));
    }

    // 숙소가 여러 개여도 집계 쿼리는 한 번만 나가는지 확인 (N+1 방지)
    @Test
    @DisplayName("숙소가 여러 개여도 리포지토리를 한 번만 호출한다")
    void getReviewSummaries_singleQuery() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(1L, 2L, 3L)))
                .willReturn(List.of());

        reviewService.getReviewSummaries(List.of(1L, 2L, 3L));

        verify(reviewRepository, times(1)).findSummariesByAccommodationIds(any());
    }

    // 빈 목록이면 쿼리를 보내지 않고 빈 Map을 돌려주는지 확인 (in () 오류 방지)
    @Test
    @DisplayName("숙소 id 목록이 비어 있으면 빈 Map을 돌려주고 리포지토리를 부르지 않는다")
    void getReviewSummaries_emptyIds() {
        Map<Long, ReviewSummary> summaries = reviewService.getReviewSummaries(List.of());

        assertThat(summaries).isEmpty();
        verify(reviewRepository, never()).findSummariesByAccommodationIds(any());
    }

    // 같은 숙소 id가 중복으로 들어와도 결과가 하나로 정리되는지 확인
    @Test
    @DisplayName("숙소 id가 중복되어도 숙소당 하나의 결과만 돌려준다")
    void getReviewSummaries_duplicateIds() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(1L, 1L, 2L)))
                .willReturn(List.of(new ReviewSummary(1L, 3, 5.0)));

        Map<Long, ReviewSummary> summaries = reviewService.getReviewSummaries(List.of(1L, 1L, 2L));

        assertThat(summaries).containsOnlyKeys(1L, 2L);
        assertThat(summaries.get(1L)).isEqualTo(new ReviewSummary(1L, 3, 5.0));
    }

    // 단건 조회가 해당 숙소의 집계 결과를 그대로 돌려주는지 확인
    @Test
    @DisplayName("숙소 하나를 조회하면 그 숙소의 리뷰 수와 평균 평점을 돌려준다")
    void getReviewSummary_success() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(35L)))
                .willReturn(List.of(new ReviewSummary(35L, 5, 3.4)));

        ReviewSummary summary = reviewService.getReviewSummary(35L);

        assertThat(summary).isEqualTo(new ReviewSummary(35L, 5, 3.4));
    }

    // 단건 조회에서 리뷰가 없을 때 null이 아니라 0 / 0.0을 돌려주는지 확인
    @Test
    @DisplayName("숙소 하나를 조회했는데 리뷰가 없으면 리뷰 수 0, 평균 평점 0.0을 돌려준다")
    void getReviewSummary_noReviews() {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(2L)))
                .willReturn(List.of());

        ReviewSummary summary = reviewService.getReviewSummary(2L);

        assertThat(summary).isEqualTo(new ReviewSummary(2L, 0, 0.0));
    }

    // DB가 준 평균이 소수 첫째 자리로 반올림되어 나가는지 확인
    @ParameterizedTest
    @CsvSource({
            "4.333333333333333, 4.3",
            "4.25, 4.3",
            "4.666666666666667, 4.7",
            "3.04, 3.0",
            "5.0, 5.0"
    })
    @DisplayName("평균 평점은 소수 첫째 자리로 반올림한다")
    void getReviewSummary_roundsAverage(double average, double expected) {
        given(reviewRepository.findSummariesByAccommodationIds(List.of(1L)))
                .willReturn(List.of(new ReviewSummary(1L, 3, average)));

        ReviewSummary summary = reviewService.getReviewSummary(1L);

        assertThat(summary.averageRating()).isEqualTo(expected);
    }

    private static final Long USER_ID = 1L;
    private static final Long RESERVATION_ID = 501L;

    private Reservation reservationOf(Long guestId, ReservationStatus status, LocalDate checkOutDate) {
        Users guest = mock(Users.class);
        given(guest.getId()).willReturn(guestId);
        Room room = new Room();
        room.setAccommodation(new Accommodation());
        Reservation reservation = new Reservation();
        reservation.setId(RESERVATION_ID);
        reservation.setUser(guest);
        reservation.setRoom(room);
        reservation.setStatus(status);
        reservation.setCheck_out_date(checkOutDate);
        return reservation;
    }

    private CreateReviewRequest requestOf(List<String> imageUrls) {
        return new CreateReviewRequest(RESERVATION_ID, 5, "바다가 바로 보여요", "방이 깨끗했습니다.", imageUrls);
    }

    private void givenSaveAssignsId(Long reviewId) {
        given(reviewRepository.saveAndFlush(any(Review.class))).willAnswer(invocation -> {
            Review review = invocation.getArgument(0);
            review.setId(reviewId);
            return review;
        });
    }

    private Review captureSavedReview() {
        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).saveAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("리뷰를 작성하면 예약·작성자·숙소·내용·이미지를 저장하고 reviewId를 돌려준다")
    void createReview_success() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        given(reviewRepository.existsByReservationId(RESERVATION_ID)).willReturn(false);
        givenSaveAssignsId(77L);

        CreateReviewResponse response = reviewService.createReview(USER_ID, requestOf(List.of("/a.jpg", "/b.jpg")));

        assertThat(response.reviewId()).isEqualTo(77L);
        Review saved = captureSavedReview();
        assertThat(saved.getReservation()).isSameAs(reservation);
        assertThat(saved.getUser()).isSameAs(reservation.getUser());
        assertThat(saved.getAccommodation()).isSameAs(reservation.getRoom().getAccommodation());
        assertThat(saved.getRating()).isEqualTo(5);
        assertThat(saved.getTitle()).isEqualTo("바다가 바로 보여요");
        assertThat(saved.getBody()).isEqualTo("방이 깨끗했습니다.");
        assertThat(saved.getImages()).extracting(ReviewImage::getUrl).containsExactly("/a.jpg", "/b.jpg");
        assertThat(saved.getImages()).allSatisfy(image -> assertThat(image.getReview()).isSameAs(saved));
        verify(userService).findActiveUser(USER_ID);
    }

    @Test
    @DisplayName("imageUrls가 없으면 이미지 없이 저장한다")
    void createReview_withoutImages() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        givenSaveAssignsId(78L);

        CreateReviewResponse response = reviewService.createReview(USER_ID, requestOf(null));

        assertThat(response.reviewId()).isEqualTo(78L);
        assertThat(captureSavedReview().getImages()).isEmpty();
    }

    @Test
    @DisplayName("title과 body가 없으면 null로 저장한다")
    void createReview_withoutTitleAndBody() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        givenSaveAssignsId(79L);

        reviewService.createReview(USER_ID, new CreateReviewRequest(RESERVATION_ID, 3, null, null, null));

        Review saved = captureSavedReview();
        assertThat(saved.getRating()).isEqualTo(3);
        assertThat(saved.getTitle()).isNull();
        assertThat(saved.getBody()).isNull();
    }

    @Test
    @DisplayName("체크아웃 당일에는 리뷰를 작성할 수 있다")
    void createReview_onCheckOutDate() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now());
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        givenSaveAssignsId(80L);

        CreateReviewResponse response = reviewService.createReview(USER_ID, requestOf(null));

        assertThat(response.reviewId()).isEqualTo(80L);
    }

    @Test
    @DisplayName("체크아웃이 내일이면 REVIEW_NOT_ALLOWED를 던지고 저장하지 않는다")
    void createReview_beforeCheckOut() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().plusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_ALLOWED);

        verify(reviewRepository, never()).existsByReservationId(any());
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @ParameterizedTest
    @EnumSource(value = ReservationStatus.class, names = {"PENDING", "CANCELLED"})
    @DisplayName("예약이 CONFIRMED가 아니면 체크아웃이 지났어도 REVIEW_NOT_ALLOWED를 던진다")
    void createReview_notConfirmed(ReservationStatus status) {
        Reservation reservation = reservationOf(USER_ID, status, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_ALLOWED);

        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("남의 예약이면 예약 상태와 관계없이 RESERVATION_ACCESS_DENIED를 던진다")
    void createReview_notMyReservation() {
        Reservation reservation = reservationOf(2L, ReservationStatus.PENDING, LocalDate.now().plusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESERVATION_ACCESS_DENIED);

        verify(reviewRepository, never()).existsByReservationId(any());
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("예약이 없으면 RESERVATION_NOT_FOUND를 던지고 저장하지 않는다")
    void createReview_reservationNotFound() {
        given(reservationService.getOrThrow(RESERVATION_ID))
                .willThrow(new BusinessException(ErrorCode.RESERVATION_NOT_FOUND));

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.RESERVATION_NOT_FOUND);

        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("이미 리뷰가 있는 예약이면 REVIEW_ALREADY_EXISTS를 던지고 저장하지 않는다")
    void createReview_alreadyExists() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        given(reviewRepository.existsByReservationId(RESERVATION_ID)).willReturn(true);

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_ALREADY_EXISTS);

        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("저장 중 유니크 제약에 걸리면 REVIEW_ALREADY_EXISTS를 던진다")
    void createReview_uniqueViolation() {
        Reservation reservation = reservationOf(USER_ID, ReservationStatus.CONFIRMED, LocalDate.now().minusDays(1));
        given(reservationService.getOrThrow(RESERVATION_ID)).willReturn(reservation);
        given(reviewRepository.existsByReservationId(RESERVATION_ID)).willReturn(false);
        given(reviewRepository.saveAndFlush(any(Review.class)))
                .willThrow(new DataIntegrityViolationException("uk_review_reservation"));

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_ALREADY_EXISTS);
    }

    @Test
    @DisplayName("회원이 없거나 탈퇴했으면 UNAUTHORIZED를 던지고 예약을 조회하지 않는다")
    void createReview_userNotFound() {
        given(userService.findActiveUser(USER_ID)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> reviewService.createReview(USER_ID, requestOf(null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);

        verify(reservationService, never()).getOrThrow(any());
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    private Review reviewOf(Long reviewId, List<String> imageUrls) {
        Accommodation accommodation = new Accommodation();
        accommodation.setId(12L);
        accommodation.setName("해운대 오션뷰 호텔");
        Reservation reservation = new Reservation();
        reservation.setId(RESERVATION_ID);
        Review review = new Review();
        review.setId(reviewId);
        review.setReservation(reservation);
        review.setAccommodation(accommodation);
        review.setRating(5);
        review.setTitle("바다가 바로 보여요");
        review.setBody("방이 깨끗했습니다.");
        review.setCreated_at(LocalDateTime.of(2026, 12, 1, 15, 3, 7));
        imageUrls.forEach(url -> review.getImages().add(new ReviewImage(review, url)));
        return review;
    }

    @Test
    @DisplayName("내 리뷰 목록을 조회하면 리뷰를 응답 DTO로 바꿔 페이지로 돌려준다")
    void getMyReviews_success() {
        Review review = reviewOf(77L, List.of("/a.jpg", "/b.jpg"));
        given(reviewRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(review), PageRequest.of(0, 20), 1));

        Page<MyReviewResponse> page = reviewService.getMyReviews(USER_ID, PageRequest.of(0, 20));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).containsExactly(new MyReviewResponse(
                77L, RESERVATION_ID, new MyReviewResponse.AccommodationSummary(12L, "해운대 오션뷰 호텔"),
                5, "바다가 바로 보여요", "방이 깨끗했습니다.", List.of("/a.jpg", "/b.jpg"),
                LocalDateTime.of(2026, 12, 1, 15, 3, 7)));
        verify(userService).findActiveUser(USER_ID);
    }

    @Test
    @DisplayName("이미지가 없는 리뷰는 imageUrls를 빈 목록으로 돌려준다")
    void getMyReviews_withoutImages() {
        Review review = reviewOf(70L, List.of());
        review.setTitle(null);
        review.setBody(null);
        given(reviewRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(review), PageRequest.of(0, 20), 1));

        MyReviewResponse response = reviewService.getMyReviews(USER_ID, PageRequest.of(0, 20)).getContent().get(0);

        assertThat(response.imageUrls()).isEmpty();
        assertThat(response.title()).isNull();
        assertThat(response.body()).isNull();
    }

    @Test
    @DisplayName("page와 size는 그대로 넘기고, 요청의 정렬은 버리고 최신순으로 조회한다")
    void getMyReviews_forcesLatestSort() {
        given(reviewRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(2, 5), 0));

        reviewService.getMyReviews(USER_ID, PageRequest.of(2, 5, Sort.by(Sort.Direction.ASC, "rating")));

        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(reviewRepository).findByUserId(eq(USER_ID), captor.capture());
        Pageable passed = captor.getValue();
        assertThat(passed.getPageNumber()).isEqualTo(2);
        assertThat(passed.getPageSize()).isEqualTo(5);
        assertThat(passed.getSort()).isEqualTo(ReviewSort.LATEST.toSort());
        assertThat(passed.getSort()).isEqualTo(
                Sort.by(Sort.Direction.DESC, "created_at").and(Sort.by(Sort.Direction.DESC, "id")));
    }

    @Test
    @DisplayName("쓴 리뷰가 없으면 빈 페이지를 돌려준다")
    void getMyReviews_empty() {
        given(reviewRepository.findByUserId(eq(USER_ID), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        Page<MyReviewResponse> page = reviewService.getMyReviews(USER_ID, PageRequest.of(0, 20));

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    @Test
    @DisplayName("내 리뷰 목록 조회 시 회원이 없거나 탈퇴했으면 UNAUTHORIZED를 던지고 리뷰를 조회하지 않는다")
    void getMyReviews_userNotFound() {
        given(userService.findActiveUser(USER_ID)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> reviewService.getMyReviews(USER_ID, PageRequest.of(0, 20)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);

        verify(reviewRepository, never()).findByUserId(any(), any());
    }

    private Review reviewWrittenBy(Long authorId) {
        Users author = mock(Users.class);
        given(author.getId()).willReturn(authorId);
        Review review = reviewOf(77L, List.of("/a.jpg"));
        review.setUser(author);
        return review;
    }

    @Test
    @DisplayName("리뷰를 삭제하면 삭제 일시를 기록하고 이미지는 그대로 둔다")
    void deleteReview_success() {
        Review review = reviewWrittenBy(USER_ID);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        reviewService.deleteReview(USER_ID, 77L);

        assertThat(review.isDeleted()).isTrue();
        assertThat(review.getImages()).hasSize(1);
        verify(userService).findActiveUser(USER_ID);
        verify(reviewRepository, never()).delete(any());
        verify(reviewRepository, never()).deleteById(any());
    }

    @Test
    @DisplayName("리뷰가 없거나 이미 삭제됐으면 REVIEW_NOT_FOUND를 던진다")
    void deleteReview_notFound() {
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.deleteReview(USER_ID, 77L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_FOUND);
    }

    @Test
    @DisplayName("남의 리뷰면 NOT_REVIEW_AUTHOR를 던지고 삭제하지 않는다")
    void deleteReview_notAuthor() {
        Review review = reviewWrittenBy(2L);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        assertThatThrownBy(() -> reviewService.deleteReview(USER_ID, 77L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_REVIEW_AUTHOR);

        assertThat(review.isDeleted()).isFalse();
    }

    @Test
    @DisplayName("리뷰 삭제 시 회원이 없거나 탈퇴했으면 UNAUTHORIZED를 던지고 리뷰를 조회하지 않는다")
    void deleteReview_userNotFound() {
        given(userService.findActiveUser(USER_ID)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> reviewService.deleteReview(USER_ID, 77L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);

        verify(reviewRepository, never()).findActiveById(any());
    }

    @Test
    @DisplayName("리뷰를 수정하면 보낸 필드만 바꾸고 수정된 리뷰를 돌려준다")
    void updateReview_onlySentFields() {
        Review review = reviewWrittenBy(USER_ID);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        UpdateReviewResponse response =
                reviewService.updateReview(USER_ID, 77L, new UpdateReviewRequest(2, null, null, null));

        assertThat(review.getRating()).isEqualTo(2);
        assertThat(review.getTitle()).isEqualTo("바다가 바로 보여요");
        assertThat(review.getBody()).isEqualTo("방이 깨끗했습니다.");
        assertThat(review.getImages()).extracting(ReviewImage::getUrl).containsExactly("/a.jpg");
        assertThat(response).isEqualTo(new UpdateReviewResponse(
                77L, RESERVATION_ID, new UpdateReviewResponse.AccommodationSummary(12L, "해운대 오션뷰 호텔"),
                2, "바다가 바로 보여요", "방이 깨끗했습니다.", List.of("/a.jpg"),
                LocalDateTime.of(2026, 12, 1, 15, 3, 7), review.getUpdated_at()));
        verify(userService).findActiveUser(USER_ID);
        verify(reviewRepository).saveAndFlush(review);
    }

    @Test
    @DisplayName("리뷰 수정 시 title과 body를 보내면 그 값으로 바꾼다")
    void updateReview_titleAndBody() {
        Review review = reviewWrittenBy(USER_ID);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        reviewService.updateReview(USER_ID, 77L, new UpdateReviewRequest(null, "새 제목", "새 본문", null));

        assertThat(review.getRating()).isEqualTo(5);
        assertThat(review.getTitle()).isEqualTo("새 제목");
        assertThat(review.getBody()).isEqualTo("새 본문");
    }

    @Test
    @DisplayName("리뷰 수정 시 imageUrls를 보내면 기존 리스트를 유지한 채 내용을 보낸 순서대로 교체한다")
    void updateReview_replacesImages() {
        Review review = reviewWrittenBy(USER_ID);
        List<ReviewImage> originalList = review.getImages();
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        UpdateReviewResponse response = reviewService.updateReview(
                USER_ID, 77L, new UpdateReviewRequest(null, null, null, List.of("/c.jpg", "/b.jpg")));

        assertThat(review.getImages()).isSameAs(originalList);
        assertThat(review.getImages()).extracting(ReviewImage::getUrl).containsExactly("/c.jpg", "/b.jpg");
        assertThat(review.getImages()).allSatisfy(image -> assertThat(image.getReview()).isSameAs(review));
        assertThat(response.imageUrls()).containsExactly("/c.jpg", "/b.jpg");
    }

    @Test
    @DisplayName("리뷰 수정 시 imageUrls가 빈 목록이면 이미지를 모두 지운다")
    void updateReview_clearsImages() {
        Review review = reviewWrittenBy(USER_ID);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        UpdateReviewResponse response =
                reviewService.updateReview(USER_ID, 77L, new UpdateReviewRequest(null, null, null, List.of()));

        assertThat(review.getImages()).isEmpty();
        assertThat(response.imageUrls()).isEmpty();
    }

    @Test
    @DisplayName("리뷰를 수정하면 이미지만 바꿔도 수정 일시를 갱신한다")
    void updateReview_touchesUpdatedAt() {
        Review review = reviewWrittenBy(USER_ID);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));
        LocalDateTime before = LocalDateTime.now();

        UpdateReviewResponse response =
                reviewService.updateReview(USER_ID, 77L, new UpdateReviewRequest(null, null, null, List.of("/c.jpg")));

        assertThat(review.getUpdated_at()).isAfterOrEqualTo(before);
        assertThat(response.updatedAt()).isEqualTo(review.getUpdated_at());
    }

    @Test
    @DisplayName("리뷰 수정 시 보낸 필드가 없으면 INVALID_INPUT을 던지고 회원과 리뷰를 조회하지 않는다")
    void updateReview_emptyRequest() {
        assertThatThrownBy(() -> reviewService.updateReview(
                USER_ID, 77L, new UpdateReviewRequest(null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.INVALID_INPUT);

        verify(userService, never()).findActiveUser(any());
        verify(reviewRepository, never()).findActiveById(any());
    }

    @Test
    @DisplayName("리뷰 수정 시 리뷰가 없거나 삭제됐으면 REVIEW_NOT_FOUND를 던진다")
    void updateReview_notFound() {
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> reviewService.updateReview(
                USER_ID, 77L, new UpdateReviewRequest(2, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.REVIEW_NOT_FOUND);

        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("리뷰 수정 시 남의 리뷰면 NOT_REVIEW_AUTHOR를 던지고 바꾸지 않는다")
    void updateReview_notAuthor() {
        Review review = reviewWrittenBy(2L);
        given(reviewRepository.findActiveById(77L)).willReturn(Optional.of(review));

        assertThatThrownBy(() -> reviewService.updateReview(
                USER_ID, 77L, new UpdateReviewRequest(2, "새 제목", null, List.of())))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.NOT_REVIEW_AUTHOR);

        assertThat(review.getRating()).isEqualTo(5);
        assertThat(review.getTitle()).isEqualTo("바다가 바로 보여요");
        assertThat(review.getImages()).hasSize(1);
        assertThat(review.getUpdated_at()).isNull();
        verify(reviewRepository, never()).saveAndFlush(any());
    }

    @Test
    @DisplayName("리뷰 수정 시 회원이 없거나 탈퇴했으면 UNAUTHORIZED를 던지고 리뷰를 조회하지 않는다")
    void updateReview_userNotFound() {
        given(userService.findActiveUser(USER_ID)).willThrow(new BusinessException(ErrorCode.UNAUTHORIZED));

        assertThatThrownBy(() -> reviewService.updateReview(
                USER_ID, 77L, new UpdateReviewRequest(2, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(ErrorCode.UNAUTHORIZED);

        verify(reviewRepository, never()).findActiveById(any());
    }
}
