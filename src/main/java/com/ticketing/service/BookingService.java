package com.ticketing.service;

import com.ticketing.entity.*;
import com.ticketing.exception.SeatUnavailableException;
import com.ticketing.repository.ReservationRepository;
import com.ticketing.repository.SeatRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
@RequiredArgsConstructor
public class BookingService {

    private final SeatRepository seatRepository;
    private final ReservationRepository reservationRepository;
    private final RedissonClient redissonClient;

    private static final String SEAT_LOCK_PREFIX = "seat_lock:";

    @Transactional
    public Reservation reserveSeat(Long seatId, User user) {
        String lockKey = SEAT_LOCK_PREFIX + seatId;
        RLock lock = redissonClient.getLock(lockKey);

        try {
            // Attempt to acquire lock for 2 seconds, hold for 5 minutes
            boolean isLocked = lock.tryLock(2, 300, TimeUnit.SECONDS);
            
            if (!isLocked) {
                throw new SeatUnavailableException("Seat is currently being processed by another user.");
            }

            Seat seat = seatRepository.findById(seatId)
                    .orElseThrow(() -> new RuntimeException("Seat not found"));

            if (seat.getStatus() != SeatStatus.AVAILABLE) {
                throw new SeatUnavailableException("Seat is no longer available.");
            }

            // Update Seat status (Optimistic locking @Version will check here)
            seat.setStatus(SeatStatus.LOCKED);
            seatRepository.save(seat);

            // Create Reservation
            Reservation reservation = Reservation.builder()
                    .user(user)
                    .seat(seat)
                    .status("PENDING")
                    .expiresAt(LocalDateTime.now().plusMinutes(5))
                    .build();

            return reservationRepository.save(reservation);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Lock acquisition interrupted", e);
        } finally {
            // We DON'T unlock here if we want to hold the seat for 5 mins in Redis too
            // However, usually we unlock the distributed lock and rely on the DB status
            // For true high-frequency, we might keep the lock or a separate 'held' key in Redis.
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }
}
