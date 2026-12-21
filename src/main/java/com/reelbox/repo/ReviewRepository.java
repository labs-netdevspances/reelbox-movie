package com.reelbox.repo;

import com.reelbox.domain.Movie;
import com.reelbox.domain.Review;
import com.reelbox.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    List<Review> findByMovieOrderByCreatedAtDesc(Movie movie);
    Optional<Review> findByUserAndMovie(User user, Movie movie);
    long countByUser(User user);
    void deleteByMovie(Movie movie);
}
