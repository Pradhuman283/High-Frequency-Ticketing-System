package com.ticketing.controller;

import com.ticketing.entity.Reservation;
import com.ticketing.entity.User;
import com.ticketing.service.BookingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;

    @PostMapping("/reserve/{seatId}")
    public ResponseEntity<Reservation> reserveSeat(@PathVariable Long seatId) {
        // In a real app, User would be extracted from SecurityContext
        // For demonstration, we'll assume a mock user
        User mockUser = User.builder().id(1L).username("testuser").build();
        
        Reservation reservation = bookingService.reserveSeat(seatId, mockUser);
        return ResponseEntity.ok(reservation);
    }
}
