package com.reelbox.repo;

import com.reelbox.domain.Movie;
import com.reelbox.domain.Rental;
import com.reelbox.domain.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Long>, JpaSpecificationExecutor<Rental> {

    long countByUserAndReturnedAtIsNull(User user);

    long countByMovieAndReturnedAtIsNull(Movie movie);

    long countByUser(User user);

    boolean existsByMovie(Movie movie);

    boolean existsByUserAndMovie(User user, Movie movie);

    boolean existsByUserAndReturnedAtIsNullAndDueAtBefore(User user, LocalDateTime now);

    Optional<Rental> findFirstByUserAndMovieAndReturnedAtIsNull(User user, Movie movie);

    List<Rental> findByUserAndReturnedAtIsNullOrderByDueAtAsc(User user);

    List<Rental> findTop100ByUserAndReturnedAtIsNotNullOrderByReturnedAtDesc(User user);

    List<Rental> findByUserOrderByRentedAtDesc(User user);

    List<Rental> findTop10ByOrderByRentedAtDesc();

    List<Rental> findTop10ByReturnedAtIsNullAndDueAtBeforeOrderByDueAtAsc(LocalDateTime now);

    long countByReturnedAtIsNull();

    long countByReturnedAtIsNullAndDueAtBefore(LocalDateTime now);

    @Query("select r from Rental r where r.user = :user and r.returnedAt is not null and r.lateFee > 0 and r.lateFeePaid = false")
    List<Rental> findUnpaidFees(@Param("user") User user);

    @Query("select coalesce(sum(r.lateFee), 0) from Rental r where r.returnedAt is not null and r.lateFeePaid = false")
    BigDecimal sumUnpaidFees();

    /** [movieId, rentalCount] for the most-rented movies. */
    @Query("select r.movie.id, count(r) from Rental r group by r.movie.id order by count(r) desc")
    List<Object[]> topMovieIds(Pageable pageable);
}
