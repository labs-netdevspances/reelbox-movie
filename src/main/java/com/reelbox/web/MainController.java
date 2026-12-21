package com.reelbox.web;

import com.reelbox.domain.*;
import com.reelbox.repo.*;
import com.reelbox.service.CatalogFilter;
import com.reelbox.service.CatalogService;
import com.reelbox.service.CurrentUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.*;

@Controller
public class MainController {

    private final MovieRepository movies;
    private final GenreRepository genres;
    private final ActorRepository actors;
    private final DirectorRepository directors;
    private final ReviewRepository reviews;
    private final RentalRepository rentals;
    private final WishlistRepository wishlist;
    private final CatalogService catalog;
    private final CurrentUser currentUser;
    private final JdbcTemplate jdbc;

    public MainController(MovieRepository movies, GenreRepository genres, ActorRepository actors,
                          DirectorRepository directors, ReviewRepository reviews, RentalRepository rentals,
                          WishlistRepository wishlist, CatalogService catalog, CurrentUser currentUser,
                          JdbcTemplate jdbc) {
        this.movies = movies;
        this.genres = genres;
        this.actors = actors;
        this.directors = directors;
        this.reviews = reviews;
        this.rentals = rentals;
        this.wishlist = wishlist;
        this.catalog = catalog;
        this.currentUser = currentUser;
        this.jdbc = jdbc;
    }

    @GetMapping("/")
    public String index(Model model) {
        List<Movie> topRated = movies.findTop12ByActiveTrueAndImdbRatingNotNullOrderByImdbRatingDescTitleAsc();
        Movie spotlight = movies.findFirstByActiveTrueAndFeaturedTrue()      // chosen in the admin
                .or(() -> topRated.stream().filter(m -> m.getPosterUrl() != null && m.isAvailable()).findFirst())
                .orElse(topRated.isEmpty() ? null : topRated.get(0));
        model.addAttribute("spotlight", spotlight);
        model.addAttribute("topRated", topRated);
        model.addAttribute("popular", movies.findTop12ByActiveTrueAndRentalCountGreaterThanOrderByRentalCountDesc(0));
        model.addAttribute("newReleases", movies.findTop12ByActiveTrueOrderByReleaseYearDescCreatedAtDesc());
        model.addAttribute("genres", genres.findAllByOrderByNameAsc());
        return "index";
    }

    @GetMapping("/movies")
    public String catalog(@RequestParam(required = false) String q,
                          @RequestParam(required = false) Long genre,
                          @RequestParam(required = false) Integer year,
                          @RequestParam(required = false) String mpaa,
                          @RequestParam(name = "min_score", required = false) Double minScore,
                          @RequestParam(required = false) String available,
                          @RequestParam(required = false) String sort,
                          @RequestParam(defaultValue = "1") int page,
                          Model model) {
        var filter = new CatalogFilter(q, genre, year, mpaa, minScore, "1".equals(available), sort);
        model.addAttribute("filter", filter);
        model.addAttribute("page", catalog.search(filter, page));
        model.addAttribute("genres", genres.findAllByOrderByNameAsc());
        model.addAttribute("years", movies.findDistinctYears());
        model.addAttribute("ratings", Movie.MPAA_RATINGS);
        model.addAttribute("sorts", CatalogFilter.SORTS);
        model.addAttribute("scores", List.of(9.0, 8.5, 8.0, 7.5, 7.0));
        return "catalog";
    }

    @GetMapping("/movies/{id}")
    public String movie(@PathVariable Long id, Model model) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        Optional<User> me = currentUser.get();
        if (!movie.isActive() && !me.map(User::isStaff).orElse(false)) throw NotFound.of();

        model.addAttribute("movie", movie);
        model.addAttribute("reviews", reviews.findByMovieOrderByCreatedAtDesc(movie));
        Review myReview = null;
        if (me.isPresent()) {
            User u = me.get();
            myReview = reviews.findByUserAndMovie(u, movie).orElse(null);
            model.addAttribute("myRental", rentals.findFirstByUserAndMovieAndReturnedAtIsNull(u, movie).orElse(null));
            model.addAttribute("hasRented", rentals.existsByUserAndMovie(u, movie));
            model.addAttribute("inWishlist", wishlist.existsByUserAndMovie(u, movie));
        }
        model.addAttribute("myReview", myReview);

        List<Movie> related = movie.getGenres().isEmpty() ? List.of()
                : new ArrayList<>(movies.findRelated(movie.getId(), movie.getGenres()));
        Collections.shuffle(related);
        model.addAttribute("related", related.subList(0, Math.min(4, related.size())));
        return "movie";
    }

    @PostMapping("/movies/{id}/review")
    @Transactional
    public String review(@PathVariable Long id, @RequestParam(required = false) Integer rating,
                         @RequestParam(required = false) String comment, RedirectAttributes ra) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        User me = currentUser.require();
        if (!rentals.existsByUserAndMovie(me, movie)) {
            Flash.add(ra, "warning", "You can only review movies you have rented.");
        } else if (rating == null || rating < 1 || rating > 5) {
            Flash.add(ra, "danger", "Please choose a rating between 1 and 5.");
        } else {
            Review r = reviews.findByUserAndMovie(me, movie).orElseGet(() -> new Review(me, movie));
            r.setRating(rating);
            String text = comment == null ? "" : comment.strip();
            r.setComment(text.isEmpty() ? null : text.substring(0, Math.min(text.length(), 2000)));
            reviews.save(r);
            Flash.add(ra, "success", "Thanks for your review!");
        }
        return "redirect:/movies/" + id + "#reviews";
    }

    @PostMapping("/reviews/{id}/delete")
    @Transactional
    public String deleteReview(@PathVariable Long id, RedirectAttributes ra) {
        Review r = reviews.findById(id).orElseThrow(NotFound::of);
        User me = currentUser.require();
        if (!r.getUser().getId().equals(me.getId()) && !me.isStaff()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        Long movieId = r.getMovie().getId();
        reviews.delete(r);
        Flash.add(ra, "info", "Review deleted.");
        return "redirect:/movies/" + movieId + "#reviews";
    }

    @PostMapping("/movies/{id}/wishlist")
    @Transactional
    public String toggleWishlist(@PathVariable Long id, @RequestParam(required = false) String next,
                                 RedirectAttributes ra) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        User me = currentUser.require();
        wishlist.findByUserAndMovie(me, movie).ifPresentOrElse(item -> {
            wishlist.delete(item);
            Flash.add(ra, "info", "Removed “" + movie.getTitle() + "” from your wishlist.");
        }, () -> {
            wishlist.save(new WishlistItem(me, movie));
            Flash.add(ra, "success", "Added “" + movie.getTitle() + "” to your wishlist.");
        });
        String target = Flash.safeNext(next);
        return "redirect:" + (target != null ? target : "/movies/" + id);
    }

    @GetMapping("/actors")
    public String actors(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "1") int page,
                         Model model) {
        Page<Actor> result = actors.findByNameContainingIgnoreCase(q.strip(),
                PageRequest.of(Math.max(page, 1) - 1, 48, Sort.by("name")));
        model.addAttribute("page", result);
        model.addAttribute("q", q.strip());
        return "actors";
    }

    @GetMapping("/actors/{id}")
    public String actor(@PathVariable Long id, Model model) {
        Actor actor = actors.findById(id).orElseThrow(NotFound::of);
        List<MovieCast> credits = actor.getCredits().stream()
                .filter(c -> c.getMovie().isActive())
                .sorted(Comparator.comparing((MovieCast c) -> Objects.requireNonNullElse(c.getMovie().getReleaseYear(), 0)).reversed())
                .toList();
        model.addAttribute("person", actor);
        model.addAttribute("kind", "Actor");
        model.addAttribute("credits", credits);
        return "person";
    }

    @GetMapping("/directors/{id}")
    public String director(@PathVariable Long id, Model model) {
        Director director = directors.findById(id).orElseThrow(NotFound::of);
        model.addAttribute("person", director);
        model.addAttribute("kind", "Director");
        model.addAttribute("movies", movies.findByDirectorAndActiveTrueOrderByReleaseYearDesc(director));
        return "person";
    }

    /** Load-balancer health check: 200 only when the database answers. */
    @GetMapping("/healthz")
    @ResponseBody
    public ResponseEntity<Map<String, String>> healthz() {
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "ok"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(Map.of("status", "database unavailable"));
        }
    }
}
