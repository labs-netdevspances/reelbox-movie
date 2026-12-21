package com.reelbox.repo;

import com.reelbox.domain.Actor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ActorRepository extends JpaRepository<Actor, Long> {
    Optional<Actor> findByNameIgnoreCase(String name);
    Page<Actor> findByNameContainingIgnoreCase(String q, Pageable pageable);
}
