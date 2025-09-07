package com.project.infrastructure.persistence.reservation;

import com.project.domain.entity.Reservation;
import com.project.domain.enums.ReservationStatus;
import com.project.interfaces.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class JpaReservationRepository implements ReservationRepository {

    private final SpringDataReservationRepository repo;

    @Override
    public Reservation save(Reservation reservation) {
        return repo.save(reservation);
    }

    @Override
    public Optional<Reservation> findById(Long id) {
        return repo.findById(id);
    }

    @Override
    public void expireHoldReservationsBefore(LocalDateTime now) {
        repo.expireHoldReservationBefore(now);
    }

    @Override
    public boolean existsActiveReservationBySeatId(Long seatId, LocalDateTime now) {
        return repo.existsActiveReservationBySeatId(seatId, now);
    }
}
