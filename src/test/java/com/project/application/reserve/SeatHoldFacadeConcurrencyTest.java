package com.project.application.reserve;

import com.project.application.service.reservation.SeatHoldFacade;
import com.project.domain.entity.Concert;
import com.project.domain.entity.Seat;
import com.project.infrastructure.persistence.reservationLookup.SpringDataConcertRepository;
import com.project.infrastructure.persistence.seat.SpringDataSeatRepository;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

@SpringBootTest(classes = kr.hhplus.be.server.ServerApplication.class)
@Testcontainers
@ActiveProfiles("test")
public class SeatHoldFacadeConcurrencyTest {

    @Autowired
    SeatHoldFacade seatHoldFacade;

    @Autowired
    SpringDataConcertRepository concertRepo;

    @Autowired
    SpringDataSeatRepository seatRepo;

    LocalDate date;
    int seatNum;

    @BeforeEach
    void setUp() {
        concertRepo.deleteAll();
        seatRepo.deleteAll();

        date = LocalDate.now().plusDays(1);
        seatNum = 10;

        Concert concert = concertRepo.save(new Concert("testConcert", date, 1L));
        seatRepo.save(new Seat(concert.getConcertId(), seatNum, BigDecimal.valueOf(10_000)));
    }

    @DisplayName("동일 좌석 동시 HOLD 경합 시 정확히 1건만 성공해야 함")
    @Test
    void OnlyOneShouldSucceedTest() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < threads; i++) {
            final long userId = 1000L + i;
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();

                try {
                    seatHoldFacade.hold(userId, date, seatNum);
                    return true;
                } catch (Exception e) {
                    return false;
                }
            }));
        }

        ready.await();
        start.countDown();

        int success = 0;
        for (Future<Boolean> f : results) {
            if (Boolean.TRUE.equals(f.get(10, TimeUnit.SECONDS))) success++;
        }

        pool.shutdownNow();

        Assertions.assertThat(success).isEqualTo(1);
    }
}
