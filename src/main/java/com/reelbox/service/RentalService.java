package com.reelbox.service;

import com.reelbox.config.RentalProperties;
import com.reelbox.domain.*;
import com.reelbox.repo.MovieRepository;
import com.reelbox.repo.PaymentRepository;
import com.reelbox.repo.RentalRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Optional;

/** Renting, returning and paying. Controllers stay thin; every rule lives here. */
@Service
@Transactional
public class RentalService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RentalRepository rentals;
    private final MovieRepository movies;
    private final PaymentRepository payments;
    private final LateFees fees;
    private final RentalProperties props;
    private final EntityManager em;

    public RentalService(RentalRepository rentals, MovieRepository movies, PaymentRepository payments,
                         LateFees fees, RentalProperties props, EntityManager em) {
        this.rentals = rentals;
        this.movies = movies;
        this.payments = payments;
        this.fees = fees;
        this.props = props;
        this.em = em;
    }

    public BigDecimal quote(Movie movie, int days) {
        return movie.getDailyRate().multiply(BigDecimal.valueOf(days)).setScale(2);
    }

    /** Why this user can't rent right now, if anything stops them. */
    @Transactional(readOnly = true)
    public Optional<String> blocker(User user) {
        try {
            checkCanRent(user);
            return Optional.empty();
        } catch (RentalException e) {
            return Optional.of(e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public void checkCanRent(User user) {
        if (!user.isActive())
            throw new RentalException("Your account is disabled.");
        if (rentals.existsByUserAndReturnedAtIsNullAndDueAtBefore(user, fees.now()))
            throw new RentalException("You have overdue rentals. Please return them before renting more.");
        if (!rentals.findUnpaidFees(user).isEmpty())
            throw new RentalException("You have unpaid late fees. Please settle them before renting more.");
        if (rentals.countByUserAndReturnedAtIsNull(user) >= props.maxActive())
            throw new RentalException("You can have at most " + props.maxActive() + " active rentals.");
    }

    public Rental rent(User user, Long movieId, int days, PaymentMethod method) {
        if (days < 1 || days > props.maxDays())
            throw new RentalException("Rental period must be between 1 and " + props.maxDays() + " days.");
        if (method == null)
            throw new RentalException("Invalid payment method.");

        Movie movie = movies.findById(movieId)
                .orElseThrow(() -> new RentalException("This movie is not available for rent."));
        // Row lock (SELECT ... FOR UPDATE) so two customers can't take the last copy at the same time
        em.lock(movie, LockModeType.PESSIMISTIC_WRITE);
        if (!movie.isActive())
            throw new RentalException("This movie is not available for rent.");

        checkCanRent(user);
        if (rentals.findFirstByUserAndMovieAndReturnedAtIsNull(user, movie).isPresent())
            throw new RentalException("You are already renting this movie.");
        if (rentals.countByMovieAndReturnedAtIsNull(movie) >= movie.getTotalCopies())
            throw new RentalException("Sorry, all copies of this movie are currently rented out.");

        LocalDateTime now = fees.now();
        Rental rental = rentals.save(new Rental(user, movie, now, days));
        payments.save(new Payment(user, rental, rental.getRentalFee(), PaymentKind.RENTAL, method,
                reference("RNT", now), now));
        return rental;
    }

    public Rental returnRental(Rental rental) {
        if (rental.isReturned())
            throw new RentalException("This rental has already been returned.");
        LocalDateTime now = fees.now();
        rental.setLateFee(fees.computeLateFee(rental, now));
        rental.setReturnedAt(now);
        rental.setLateFeePaid(rental.getLateFee().signum() == 0);
        return rental;
    }

    public Payment payLateFee(Rental rental, PaymentMethod method) {
        if (method == null)
            throw new RentalException("Invalid payment method.");
        if (!rental.isFeeOutstanding())
            throw new RentalException("There is no outstanding late fee on this rental.");
        LocalDateTime now = fees.now();
        rental.setLateFeePaid(true);
        return payments.save(new Payment(rental.getUser(), rental, rental.getLateFee(), PaymentKind.LATE_FEE,
                method, reference("FEE", now), now));
    }

    public void waiveLateFee(Rental rental) {
        if (!rental.isFeeOutstanding())
            throw new RentalException("There is no outstanding late fee on this rental.");
        rental.setLateFee(BigDecimal.ZERO.setScale(2));
        rental.setLateFeePaid(true);
    }

    @Transactional(readOnly = true)
    public BigDecimal outstandingBalance(User user) {
        return rentals.findUnpaidFees(user).stream().map(Rental::getLateFee).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String reference(String prefix, LocalDateTime now) {
        byte[] bytes = new byte[4];
        RANDOM.nextBytes(bytes);
        return prefix + "-" + now.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + HexFormat.of().withUpperCase().formatHex(bytes);
    }
}
