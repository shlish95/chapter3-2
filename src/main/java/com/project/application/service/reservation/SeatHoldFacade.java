package com.project.application.service.reservation;

import com.project.application.service.concert.SeatService;
import com.project.application.dto.ReservationResult;
import com.project.application.exception.SeatAlreadyReservedException;
import com.project.application.service.concert.ConcertService;
import com.project.domain.entity.Concert;
import com.project.domain.entity.Reservation;
import com.project.domain.entity.Seat;
import com.project.domain.enums.ReservationStatus;
import com.project.infrastructure.lock.DistributedLock;
import com.project.interfaces.repository.ReservationRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SeatHoldFacade {

    private static final Duration HOLD_TTL = Duration.ofMinutes(5);

    private final ConcertService concertService;
    private final SeatService seatService;
    private final ReservationCommandService reservationCommandService;
    private final ReservationSeatCommandService reservationSeatCommandService;
    private final ReservationRepository reservationRepository;

    /**
     * 좌석 임시 홀드(예약 요청) 흐름:
     * 1) 날짜로 콘서트 조회 → 좌석 조회
     * 2) 임계영역에서 "현재 시점" 기준 활성점유 재확인 (만료 반영)
     * 3) HOLD 예약 생성(5분 만료)
     * 4) 좌석-예약 매핑(만료시각 포함)
     * 5) 결과 DTO 반환
     */
    @Transactional
    public ReservationResult hold2(Long userId, LocalDate date, int seatNum) {
        Concert concert = concertService.findByDate(date);
        Seat seat = seatService.findByConcertIdAndSeatNum(concert.getConcertId(), seatNum);

        if (reservationRepository.existsActiveReservationBySeatId(seat.getSeatId(), LocalDateTime.now())) {
            throw new SeatAlreadyReservedException("이미 홀드되었거나 예약된 좌석입니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(HOLD_TTL.toMinutes());

        Reservation reservation = reservationCommandService.create(
                userId, concert.getConcertId(), ReservationStatus.HOLD, now, expiresAt
        );

        reservationSeatCommandService.createTemporaryAllocation(
                reservation.getReservationId(), seat.getSeatId(), expiresAt
        );

        return new ReservationResult(
                reservation.getReservationId(),
                seatNum,
                expiresAt,
                reservation.getStatus()
        );
    }

    @DistributedLock(key = "'seat:' + #date + ':' + #seatNum", waitTime = 3L, leaseTime = 5L)
    public ReservationResult hold(Long userId, LocalDate date, int seatNum) {
        Seat seat = findSeatByDateAndSeatNum(date, seatNum);
        Concert concert = concertService.findByDate(date);

        if (reservationRepository.existsActiveReservationBySeatId(seat.getSeatId(), LocalDateTime.now())) {
            throw new SeatAlreadyReservedException("이미 홀드되었거나 예약된 좌석입니다.");
        }

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(HOLD_TTL.toMinutes());

        Reservation reservation = reservationCommandService.create(userId, concert.getConcertId(), ReservationStatus.HOLD, now, expiresAt);

        reservationSeatCommandService.createTemporaryAllocation(
                reservation.getReservationId(), seat.getSeatId(), expiresAt
        );

        return new ReservationResult(
                reservation.getReservationId(),
                seatNum,
                expiresAt,
                reservation.getStatus()
        );
    }

    private Seat findSeatByDateAndSeatNum(LocalDate date, int seatNum) {
        Concert concert = concertService.findByDate(date);
        return seatService.findByConcertIdAndSeatNum(concert.getConcertId(), seatNum);
    }
}
