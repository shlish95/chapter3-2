package com.project.interfaces.repository;

import com.project.domain.entity.Reservation;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ReservationRepository {
    Reservation save(Reservation reservation);
    Optional<Reservation> findById(Long id);

    boolean existsActiveReservationBySeatId(Long seatId, LocalDateTime now);

    default boolean existsReservationByUserId(Long seatId) {
        return existsActiveReservationBySeatId(seatId, LocalDateTime.now());
    }

    void expireHoldReservationsBefore(LocalDateTime now);
}
