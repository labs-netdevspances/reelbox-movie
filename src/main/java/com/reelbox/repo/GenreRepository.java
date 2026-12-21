package com.reelbox.repo;

import com.reelbox.domain.Genre;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GenreRepository extends JpaRepository<Genre, Long> {
    List<Genre> findAllByOrderByNameAsc();
    Optional<Genre> findByNameIgnoreCase(String name);
}
