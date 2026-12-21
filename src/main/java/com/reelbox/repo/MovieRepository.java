package com.reelbox.repo;

import com.reelbox.domain.Director;
import com.reelbox.domain.Genre;
import com.reelbox.domain.Movie;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MovieRepository extends JpaRepository<Movie, Long>, JpaSpecificationExecutor<Movie> {

    List<Movie> findTop12ByActiveTrueOrderByReleaseYearDescCreatedAtDesc();

    List<Movie> findTop12ByActiveTrueAndImdbRatingNotNullOrderByImdbRatingDescTitleAsc();

    List<Movie> findTop12ByActiveTrueAndRentalCountGreaterThanOrderByRentalCountDesc(int min);

    Optional<Movie> findFirstByActiveTrueAndFeaturedTrue();

    List<Movie> findByDirectorAndActiveTrueOrderByReleaseYearDesc(Director director);

    List<Movie> findTop12ByActiveTrueAndPosterUrlNotNullOrderByImdbRatingDesc();

    Optional<Movie> findFirstByTitleAndReleaseYear(String title, Integer year);

    @Query("select distinct m.releaseYear from Movie m where m.releaseYear is not null order by m.releaseYear desc")
    List<Integer> findDistinctYears();

    @Query("select distinct m from Movie m join m.genres g where m.active = true and m.id <> :id and g in :genres")
    List<Movie> findRelated(@Param("id") Long id, @Param("genres") Collection<Genre> genres);

    @Query("select coalesce(sum(m.totalCopies), 0) from Movie m where m.active = true")
    long sumActiveCopies();

    long countByActiveTrue();

    @Modifying
    @Query("update Movie m set m.featured = false where m.featured = true and m.id <> :id")
    void unfeatureAllExcept(@Param("id") Long id);
}
