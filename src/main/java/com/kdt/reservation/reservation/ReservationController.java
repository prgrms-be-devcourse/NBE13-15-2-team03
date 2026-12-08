package com.kdt.reservation.reservation;

import com.kdt.reservation.common.response.ApiResponse;
import com.kdt.reservation.common.response.PageResponse;
import com.kdt.reservation.reservation.dto.AccommodationReservationResponse;
import com.kdt.reservation.reservation.dto.CancelReservationResponse;
import com.kdt.reservation.reservation.dto.CreateReservationRequest;
import com.kdt.reservation.reservation.dto.CreateReservationResponse;
import com.kdt.reservation.reservation.dto.MyReservationResponse;
import com.kdt.reservation.reservation.dto.ReservationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;


@RestController
@RequiredArgsConstructor
public class ReservationController {
    private final ReservationService reservationService;

    //9.1 예약생성 POST /api/reservation
    @PostMapping("/api/reservations")
    public ApiResponse<CreateReservationResponse> create(@Valid @RequestBody CreateReservationRequest request,
                                                         @AuthenticationPrincipal Long userId){
        return this.reservationService.create(request,userId);
    }
    //9.2 나의 예약목록 조회 GET /api/reservations/me
    @GetMapping("/api/reservations/me")
    public ApiResponse<PageResponse<MyReservationResponse>> getMyReservations(
            @RequestParam ReservationStatus status,
            Pageable pageable,
            @AuthenticationPrincipal Long userId){
        return this.reservationService.findMyReservations(userId,status,pageable);
    }
    //9.3 예약 상세 GET /api/reservations/{id}
    @GetMapping("/api/reservations/{id}")
    public ApiResponse<ReservationResponse> getReservationDetail(
            @PathVariable("id")Long reservationId,
            @AuthenticationPrincipal Long userId
    ){
        return this.reservationService.findReservationDetail(reservationId,userId);
    }

    //9.4예약 취소 POST /api/resevation/{id}/cancel
    @PostMapping("/api/reservations/{id}/cancel")
    public ApiResponse<CancelReservationResponse> cancelReservation(
            @PathVariable("id") Long id
            ,@AuthenticationPrincipal Long userId
    ){
        return this.reservationService.cancel(id,userId);
    }

    //9.5 숙소의 예약 목록 GET /api/accommodations/{id}/reservations
    @GetMapping("/api/accommodations/{id}/reservations")
    public ApiResponse<PageResponse<AccommodationReservationResponse>> getList(
            @PathVariable("id") Long accommodationId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) Long roomId,
            Pageable pageable,
            @AuthenticationPrincipal Long userId
    ){
        return this.reservationService.getList(accommodationId,status,roomId,pageable,userId);
    }
}
