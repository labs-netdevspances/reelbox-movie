package com.reelbox.service;

import com.reelbox.domain.*;
import com.reelbox.repo.MovieRepository;
import jakarta.persistence.criteria.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    public static final int PAGE_SIZE = 12;

    private final MovieRepository movies;

    public CatalogService(MovieRepository movies) {
        this.movies = movies;
    }

    public Page<Movie> search(CatalogFilter f, int page) {
        return movies.findAll(spec(f), PageRequest.of(Math.max(page, 1) - 1, PAGE_SIZE));
    }

    /** Filters and ordering in one Specification; the ordering is skipped for the count query. */
    static Specification<Movie> spec(CatalogFilter f) {
        return (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            where.add(cb.isTrue(root.get("active")));

            if (!f.q().isEmpty()) {
                String like = "%" + f.q().toLowerCase() + "%";
                Join<Movie, Director> director = root.join("director", JoinType.LEFT);
                Subquery<Long> castMatch = query.subquery(Long.class);
                Root<MovieCast> c = castMatch.from(MovieCast.class);
                castMatch.select(c.get("id")).where(cb.equal(c.get("movie"), root),
                        cb.like(cb.lower(c.get("actor").get("name")), like));
                where.add(cb.or(
                        cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("description")), like),
                        cb.like(cb.lower(director.get("name")), like),
                        cb.exists(castMatch)));
            }
            if (f.genre() != null) {
                Subquery<Long> inGenre = query.subquery(Long.class);
                Root<Movie> m2 = inGenre.from(Movie.class);
                Join<Movie, Genre> g = m2.join("genres");
                inGenre.select(m2.get("id")).where(cb.equal(m2, root), cb.equal(g.get("id"), f.genre()));
                where.add(cb.exists(inGenre));
            }
            if (f.year() != null) where.add(cb.equal(root.get("releaseYear"), f.year()));
            if (f.mpaa() != null && Movie.MPAA_RATINGS.contains(f.mpaa())) where.add(cb.equal(root.get("mpaaRating"), f.mpaa()));
            if (f.minScore() != null) where.add(cb.ge(root.get("imdbRating"), BigDecimal.valueOf(f.minScore())));
            if (f.available()) where.add(cb.gt(root.get("totalCopies"), root.<Integer>get("rentedCopies")));

            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                query.orderBy(order(f.sort(), root, cb));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }

    private static List<Order> order(String sort, Root<Movie> m, CriteriaBuilder cb) {
        Order byTitle = cb.asc(m.get("title"));
        return switch (sort) {
            case "newest" -> List.of(cb.desc(m.get("releaseYear")), byTitle);
            case "popular" -> List.of(cb.desc(m.get("rentalCount")), byTitle);
            case "rating" -> List.of(cb.desc(cb.coalesce(m.<Double>get("averageRating"), 0.0)), byTitle);
            case "score" -> List.of(  // highest first, unrated last
                    cb.asc(cb.selectCase().when(cb.isNull(m.get("imdbRating")), 1).otherwise(0)),
                    cb.desc(m.get("imdbRating")), byTitle);
            case "price_asc" -> List.of(cb.asc(m.get("dailyRate")), byTitle);
            case "price_desc" -> List.of(cb.desc(m.get("dailyRate")), byTitle);
            default -> List.of(byTitle);
        };
    }
}
