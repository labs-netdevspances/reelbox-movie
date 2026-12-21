package com.reelbox.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "rentals", indexes = {@Index(columnList = "due_at"), @Index(columnList = "returned_at")})
public class Rental {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @Column(name = "rented_at", nullable = false)
    private LocalDateTime rentedAt;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "returned_at")
    private LocalDateTime returnedAt;

    @Column(name = "rental_days", nullable = false)
    private int rentalDays;

    @Column(name = "daily_rate", nullable = false, precision = 8, scale = 2)
    private BigDecimal dailyRate;

    @Column(name = "rental_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal rentalFee;

    @Column(name = "late_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal lateFee = BigDecimal.ZERO.setScale(2);

    @Column(name = "late_fee_paid", nullable = false)
    private boolean lateFeePaid;

    protected Rental() {}

    public Rental(User user, Movie movie, LocalDateTime rentedAt, int days) {
        this.user = user;
        this.movie = movie;
        this.rentedAt = rentedAt;
        this.dueAt = rentedAt.plusDays(days);
        this.rentalDays = days;
        this.dailyRate = movie.getDailyRate();
        this.rentalFee = movie.getDailyRate().multiply(BigDecimal.valueOf(days)).setScale(2);
    }

    public boolean isReturned() { return returnedAt != null; }

    /** Returned with a late fee that hasn't been paid or waived. */
    public boolean isFeeOutstanding() {
        return isReturned() && lateFee.signum() > 0 && !lateFeePaid;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Movie getMovie() { return movie; }
    public LocalDateTime getRentedAt() { return rentedAt; }
    public LocalDateTime getDueAt() { return dueAt; }
    public LocalDateTime getReturnedAt() { return returnedAt; }
    public void setReturnedAt(LocalDateTime returnedAt) { this.returnedAt = returnedAt; }
    public int getRentalDays() { return rentalDays; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public BigDecimal getRentalFee() { return rentalFee; }
    public BigDecimal getLateFee() { return lateFee; }
    public void setLateFee(BigDecimal lateFee) { this.lateFee = lateFee; }
    public boolean isLateFeePaid() { return lateFeePaid; }
    public void setLateFeePaid(boolean lateFeePaid) { this.lateFeePaid = lateFeePaid; }
}
