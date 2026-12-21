package com.reelbox.web;

import com.reelbox.domain.*;
import com.reelbox.repo.*;
import com.reelbox.service.CurrentUser;
import com.reelbox.service.LateFees;
import com.reelbox.service.RentalException;
import com.reelbox.service.RentalService;
import com.reelbox.web.form.MovieForm;
import com.reelbox.web.form.ProfileForm;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

/** Staff area. Admin-only actions are also locked down in SecurityConfig. */
@Controller
@RequestMapping("/admin")
public class AdminController {

    private static final int PER_PAGE = 20;

    private final MovieRepository movies;
    private final GenreRepository genres;
    private final DirectorRepository directors;
    private final ActorRepository actors;
    private final RentalRepository rentals;
    private final PaymentRepository payments;
    private final UserRepository users;
    private final ReviewRepository reviews;
    private final WishlistRepository wishlist;
    private final RentalService rentalService;
    private final LateFees fees;
    private final CurrentUser currentUser;

    public AdminController(MovieRepository movies, GenreRepository genres, DirectorRepository directors,
                           ActorRepository actors, RentalRepository rentals, PaymentRepository payments,
                           UserRepository users, ReviewRepository reviews, WishlistRepository wishlist,
                           RentalService rentalService, LateFees fees, CurrentUser currentUser) {
        this.movies = movies;
        this.genres = genres;
        this.directors = directors;
        this.actors = actors;
        this.rentals = rentals;
        this.payments = payments;
        this.users = users;
        this.reviews = reviews;
        this.wishlist = wishlist;
        this.rentalService = rentalService;
        this.fees = fees;
        this.currentUser = currentUser;
    }

    // ------------------------------------------------------------------ dashboard
    public record Stat(String label, String value, String tone, String icon, String link) {}
    public record MonthRevenue(String month, BigDecimal amount) {}
    public record TopMovie(Movie movie, long count) {}

    @GetMapping
    public String dashboard(Model model) {
        LocalDateTime now = fees.now();
        LocalDateTime monthStart = YearMonth.from(now).atDay(1).atStartOfDay();
        model.addAttribute("stats", List.of(
                new Stat("Revenue this month", Fmt.money(payments.sumSince(monthStart)), "orange", "bi-graph-up-arrow", "/admin/rentals?status=all"),
                new Stat("Revenue all time", Fmt.money(payments.sumAll()), "green", "bi-cash-stack", "/admin/rentals?status=all"),
                new Stat("Active rentals", String.valueOf(rentals.countByReturnedAtIsNull()), "blue", "bi-collection-play", "/admin/rentals?status=active"),
                new Stat("Overdue", String.valueOf(rentals.countByReturnedAtIsNullAndDueAtBefore(now)), "red", "bi-alarm", "/admin/rentals?status=overdue"),
                new Stat("Unpaid late fees", Fmt.money(rentals.sumUnpaidFees()), "yellow", "bi-exclamation-diamond", "/admin/rentals?status=unpaid"),
                new Stat("Customers", String.valueOf(users.countByRole(Role.CUSTOMER)), "violet", "bi-people", "/admin/users?role=CUSTOMER"),
                new Stat("Titles in catalog", String.valueOf(movies.countByActiveTrue()), "blue", "bi-film", "/admin/movies"),
                new Stat("Copies in stock", String.valueOf(movies.sumActiveCopies()), "green", "bi-disc", "/admin/movies")));

        // revenue for the last 6 months, bucketed in Java so it works on any database
        YearMonth first = YearMonth.from(now).minusMonths(5);
        Map<YearMonth, BigDecimal> buckets = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) buckets.put(first.plusMonths(i), BigDecimal.ZERO);
        for (Payment p : payments.findByCreatedAtGreaterThanEqual(first.atDay(1).atStartOfDay())) {
            buckets.computeIfPresent(YearMonth.from(p.getCreatedAt()), (k, v) -> v.add(p.getAmount()));
        }
        model.addAttribute("revenue", buckets.entrySet().stream()
                .map(e -> new MonthRevenue(e.getKey().toString(), e.getValue())).toList());

        List<Object[]> top = rentals.topMovieIds(PageRequest.of(0, 5));
        Map<Long, Movie> byId = movies.findAllById(top.stream().map(r -> (Long) r[0]).toList()).stream()
                .collect(Collectors.toMap(Movie::getId, m -> m));
        model.addAttribute("topMovies", top.stream()
                .map(r -> new TopMovie(byId.get((Long) r[0]), (Long) r[1])).filter(t -> t.movie() != null).toList());
        model.addAttribute("overdue", rentals.findTop10ByReturnedAtIsNullAndDueAtBeforeOrderByDueAtAsc(now));
        model.addAttribute("recent", rentals.findTop10ByOrderByRentedAtDesc());
        return "admin/dashboard";
    }

    // ------------------------------------------------------------------ movies
    @GetMapping("/movies")
    public String movies(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "all") String status,
                         @RequestParam(defaultValue = "1") int page, Model model) {
        String like = "%" + q.strip().toLowerCase() + "%";
        Specification<Movie> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (!q.isBlank()) {
                Join<Movie, Director> d = root.join("director", jakarta.persistence.criteria.JoinType.LEFT);
                where.add(cb.or(cb.like(cb.lower(root.get("title")), like), cb.like(cb.lower(d.get("name")), like)));
            }
            if (status.equals("active")) where.add(cb.isTrue(root.get("active")));
            if (status.equals("archived")) where.add(cb.isFalse(root.get("active")));
            return cb.and(where.toArray(Predicate[]::new));
        };
        model.addAttribute("page", movies.findAll(spec, PageRequest.of(Math.max(page, 1) - 1, PER_PAGE, Sort.by("title"))));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        return "admin/movies";
    }

    @GetMapping("/movies/new")
    public String newMovie(Model model) {
        return movieForm(new MovieForm(), null, model);
    }

    @PostMapping("/movies/new")
    @Transactional
    public String createMovie(@Valid @ModelAttribute("form") MovieForm form, BindingResult errors, Model model,
                              RedirectAttributes ra) {
        if (errors.hasErrors()) return movieForm(form, null, model);
        Movie movie = movies.save(apply(form, new Movie()));
        if (movie.isFeatured()) movies.unfeatureAllExcept(movie.getId());
        Flash.add(ra, "success", "Movie “" + movie.getTitle() + "” created.");
        return "redirect:/admin/movies";
    }

    @GetMapping("/movies/{id}/edit")
    public String editMovie(@PathVariable Long id, Model model) {
        Movie m = movies.findById(id).orElseThrow(NotFound::of);
        MovieForm f = new MovieForm();
        f.setTitle(m.getTitle());
        f.setReleaseYear(m.getReleaseYear());
        f.setReleaseDate(m.getReleaseDate());
        f.setTagline(m.getTagline());
        f.setDescription(m.getDescription());
        f.setRuntimeMinutes(m.getRuntimeMinutes());
        f.setMpaaRating(m.getMpaaRating());
        f.setImdbRating(m.getImdbRating());
        f.setLanguage(m.getLanguage());
        f.setCountry(m.getCountry());
        f.setPosterUrl(m.getPosterUrl());
        f.setDailyRate(m.getDailyRate());
        f.setTotalCopies(m.getTotalCopies());
        f.setActive(m.isActive());
        f.setFeatured(m.isFeatured());
        f.setDirectorId(m.getDirector() == null ? null : m.getDirector().getId());
        f.setGenreIds(m.getGenres().stream().map(Genre::getId).collect(Collectors.toCollection(ArrayList::new)));
        f.setCastText(m.getCast().stream()
                .map(c -> c.getCharacterName() == null ? c.getActor().getName() : c.getActor().getName() + " | " + c.getCharacterName())
                .collect(Collectors.joining("\n")));
        return movieForm(f, m, model);
    }

    @PostMapping("/movies/{id}/edit")
    @Transactional
    public String updateMovie(@PathVariable Long id, @Valid @ModelAttribute("form") MovieForm form,
                              BindingResult errors, Model model, RedirectAttributes ra) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        long rented = rentals.countByMovieAndReturnedAtIsNull(movie);
        if (form.getTotalCopies() != null && form.getTotalCopies() < rented)
            errors.rejectValue("totalCopies", "rented", rented + " copies are currently rented; total copies can't be lower.");
        if (errors.hasErrors()) return movieForm(form, movie, model);
        apply(form, movie);
        if (movie.isFeatured()) movies.unfeatureAllExcept(movie.getId());
        Flash.add(ra, "success", "Movie “" + movie.getTitle() + "” updated.");
        return "redirect:/admin/movies";
    }

    @PostMapping("/movies/{id}/toggle")
    @Transactional
    public String toggleMovie(@PathVariable Long id, @RequestHeader(value = "Referer", required = false) String referer,
                              RedirectAttributes ra) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        movie.setActive(!movie.isActive());
        Flash.add(ra, "info", "“" + movie.getTitle() + "” " + (movie.isActive() ? "restored to" : "archived from") + " the catalog.");
        return back(referer, "/admin/movies");
    }

    @PostMapping("/movies/{id}/delete")
    @Transactional
    public String deleteMovie(@PathVariable Long id, RedirectAttributes ra) {
        Movie movie = movies.findById(id).orElseThrow(NotFound::of);
        if (rentals.existsByMovie(movie)) {
            Flash.add(ra, "warning", "This movie has rental history and can't be deleted. Archive it instead.");
        } else {
            reviews.deleteByMovie(movie);
            wishlist.deleteByMovie(movie);
            movies.delete(movie);
            Flash.add(ra, "info", "“" + movie.getTitle() + "” deleted.");
        }
        return "redirect:/admin/movies";
    }

    private String movieForm(MovieForm form, Movie movie, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("movie", movie);
        model.addAttribute("allGenres", genres.findAllByOrderByNameAsc());
        model.addAttribute("allDirectors", directors.findAllByOrderByNameAsc());
        model.addAttribute("ratings", Movie.MPAA_RATINGS);
        return "admin/movie-form";
    }

    private Movie apply(MovieForm f, Movie m) {
        m.setTitle(f.getTitle().strip());
        m.setReleaseDate(f.getReleaseDate());
        Integer year = f.getReleaseYear();
        if (year == null && f.getReleaseDate() != null) year = f.getReleaseDate().getYear();
        m.setReleaseYear(year);
        m.setTagline(AuthController.blankToNull(f.getTagline()));
        m.setDescription(AuthController.blankToNull(f.getDescription()));
        m.setRuntimeMinutes(f.getRuntimeMinutes());
        m.setMpaaRating(Movie.MPAA_RATINGS.contains(f.getMpaaRating()) ? f.getMpaaRating() : null);
        m.setImdbRating(f.getImdbRating());
        m.setLanguage(AuthController.blankToNull(f.getLanguage()));
        m.setCountry(AuthController.blankToNull(f.getCountry()));
        m.setPosterUrl(AuthController.blankToNull(f.getPosterUrl()));
        m.setDailyRate(f.getDailyRate());
        m.setTotalCopies(f.getTotalCopies());
        m.setActive(f.isActive());
        m.setFeatured(f.isFeatured());

        String newDirector = AuthController.blankToNull(f.getNewDirector());
        if (newDirector != null) {
            String name = squash(newDirector);
            m.setDirector(directors.findByNameIgnoreCase(name).orElseGet(() -> directors.save(new Director(name))));
        } else {
            m.setDirector(f.getDirectorId() == null ? null : directors.findById(f.getDirectorId()).orElse(null));
        }

        m.getGenres().clear();
        m.getGenres().addAll(genres.findAllById(f.getGenreIds()));

        // Cast as "Actor | Character" lines; unknown actors are created
        List<String[]> entries = parseCast(f.getCastText());
        m.getCast().clear();
        if (m.getId() != null) movies.flush(); // delete removed credits before re-adding the same actors
        for (int i = 0; i < entries.size(); i++) {
            String name = entries.get(i)[0];
            Actor actor = actors.findByNameIgnoreCase(name).orElseGet(() -> actors.save(new Actor(name)));
            m.getCast().add(new MovieCast(m, actor, entries.get(i)[1], i));
        }
        return m;
    }

    /** "Actor | Character" lines to [actor, character] pairs, de-duplicated, order kept. */
    static List<String[]> parseCast(String text) {
        List<String[]> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (text == null) return out;
        for (String line : text.split("\\R")) {
            if (line.isBlank()) continue;
            int bar = line.indexOf('|');
            String name = squash(bar < 0 ? line : line.substring(0, bar));
            String character = bar < 0 ? "" : line.substring(bar + 1).strip();
            if (name.length() > 120) name = name.substring(0, 120);
            if (character.length() > 120) character = character.substring(0, 120);
            if (!name.isEmpty() && seen.add(name.toLowerCase())) {
                out.add(new String[]{name, character.isEmpty() ? null : character});
            }
        }
        return out;
    }

    private static String squash(String s) {
        return String.join(" ", s.strip().split("\\s+"));
    }

    // ------------------------------------------------------------------ rentals
    @GetMapping("/rentals")
    public String rentals(@RequestParam(defaultValue = "active") String status, @RequestParam(defaultValue = "") String q,
                          @RequestParam(defaultValue = "1") int page, Model model) {
        LocalDateTime now = fees.now();
        if (!List.of("active", "overdue", "unpaid", "returned").contains(status)) status = "all";
        String st = status;
        String like = "%" + q.strip().toLowerCase() + "%";
        Specification<Rental> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            switch (st) {
                case "active" -> where.add(cb.isNull(root.get("returnedAt")));
                case "overdue" -> {
                    where.add(cb.isNull(root.get("returnedAt")));
                    where.add(cb.lessThan(root.get("dueAt"), now));
                }
                case "returned" -> where.add(cb.isNotNull(root.get("returnedAt")));
                case "unpaid" -> {
                    where.add(cb.isNotNull(root.get("returnedAt")));
                    where.add(cb.gt(root.get("lateFee"), BigDecimal.ZERO));
                    where.add(cb.isFalse(root.get("lateFeePaid")));
                }
                default -> { }
            }
            if (!q.isBlank()) {
                var u = root.join("user");
                var m = root.join("movie");
                where.add(cb.or(cb.like(cb.lower(m.get("title")), like), cb.like(cb.lower(u.get("email")), like),
                        cb.like(cb.lower(u.get("firstName")), like), cb.like(cb.lower(u.get("lastName")), like)));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        Sort sort = st.equals("active") || st.equals("overdue") ? Sort.by("dueAt") : Sort.by(Sort.Direction.DESC, "rentedAt");
        model.addAttribute("page", rentals.findAll(spec, PageRequest.of(Math.max(page, 1) - 1, PER_PAGE, sort)));
        model.addAttribute("status", status);
        model.addAttribute("q", q);
        return "admin/rentals";
    }

    @PostMapping("/rentals/{id}/return")
    public String checkIn(@PathVariable Long id, @RequestHeader(value = "Referer", required = false) String referer,
                          RedirectAttributes ra) {
        Rental rental = rentals.findById(id).orElseThrow(NotFound::of);
        try {
            rentalService.returnRental(rental);
            String msg = "Rental #" + rental.getId() + " checked in.";
            if (rental.getLateFee().signum() > 0) msg += " Late fee: " + Fmt.money(rental.getLateFee()) + ".";
            Flash.add(ra, "success", msg);
        } catch (RentalException e) {
            Flash.add(ra, "warning", e.getMessage());
        }
        return back(referer, "/admin/rentals");
    }

    @PostMapping("/rentals/{id}/waive")
    public String waive(@PathVariable Long id, @RequestHeader(value = "Referer", required = false) String referer,
                        RedirectAttributes ra) {
        Rental rental = rentals.findById(id).orElseThrow(NotFound::of);
        try {
            rentalService.waiveLateFee(rental);
            Flash.add(ra, "info", "Late fee on rental #" + rental.getId() + " waived.");
        } catch (RentalException e) {
            Flash.add(ra, "warning", e.getMessage());
        }
        return back(referer, "/admin/rentals");
    }

    // ------------------------------------------------------------------ users
    @GetMapping("/users")
    public String users(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String role,
                        @RequestParam(defaultValue = "1") int page, Model model) {
        String like = "%" + q.strip().toLowerCase() + "%";
        Role r = Arrays.stream(Role.values()).filter(x -> x.name().equals(role)).findFirst().orElse(null);
        Specification<User> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (!q.isBlank()) where.add(cb.or(cb.like(cb.lower(root.get("email")), like),
                    cb.like(cb.lower(root.get("firstName")), like), cb.like(cb.lower(root.get("lastName")), like),
                    cb.like(cb.lower(root.get("phone")), like)));
            if (r != null) where.add(cb.equal(root.get("role"), r));
            return cb.and(where.toArray(Predicate[]::new));
        };
        Page<User> result = users.findAll(spec, PageRequest.of(Math.max(page, 1) - 1, PER_PAGE,
                Sort.by(Sort.Direction.DESC, "createdAt")));
        model.addAttribute("page", result);
        model.addAttribute("activeCounts", result.getContent().stream()
                .collect(Collectors.toMap(User::getId, rentals::countByUserAndReturnedAtIsNull)));
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("roles", Role.values());
        return "admin/users";
    }

    @GetMapping("/users/{id}")
    public String user(@PathVariable Long id, Model model) {
        User user = users.findById(id).orElseThrow(NotFound::of);
        ProfileForm f = new ProfileForm();
        f.setFirstName(user.getFirstName());
        f.setLastName(user.getLastName());
        f.setPhone(user.getPhone());
        f.setAddress(user.getAddress());
        f.setRole(user.getRole().name());
        f.setActive(user.isActive());
        model.addAttribute("form", f);
        return userPage(user, model);
    }

    @PostMapping("/users/{id}")
    @Transactional
    public String updateUser(@PathVariable Long id, @Valid @ModelAttribute("form") ProfileForm form,
                             BindingResult errors, Model model, RedirectAttributes ra) {
        User user = users.findById(id).orElseThrow(NotFound::of);
        Role role = Arrays.stream(Role.values()).filter(x -> x.name().equals(form.getRole())).findFirst().orElse(null);
        if (role == null) errors.rejectValue("role", "invalid", "Choose a role.");
        if (user.getId().equals(currentUser.require().getId()) && (role != Role.ADMIN || !form.isActive()))
            errors.reject("self", "You can't demote or disable your own account.");
        if (errors.hasErrors()) {
            errors.getGlobalErrors().forEach(e -> Flash.add(model, "danger", e.getDefaultMessage()));
            return userPage(user, model);
        }
        user.setFirstName(form.getFirstName().strip());
        user.setLastName(form.getLastName().strip());
        user.setPhone(AuthController.blankToNull(form.getPhone()));
        user.setAddress(AuthController.blankToNull(form.getAddress()));
        user.setRole(role);
        user.setActive(form.isActive());
        Flash.add(ra, "success", "User updated.");
        return "redirect:/admin/users/" + id;
    }

    private String userPage(User user, Model model) {
        model.addAttribute("user", user);
        model.addAttribute("rentals", rentals.findByUserOrderByRentedAtDesc(user));
        model.addAttribute("payments", payments.findByUserOrderByCreatedAtDesc(user));
        model.addAttribute("balance", rentalService.outstandingBalance(user));
        model.addAttribute("roles", Role.values());
        return "admin/user";
    }

    /** Back to the page the form was on, if it's on this site. */
    private static String back(String referer, String fallback) {
        if (referer != null) {
            try {
                var uri = java.net.URI.create(referer);
                String local = uri.getRawPath() + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                if (Flash.safeNext(local) != null) return "redirect:" + local;
            } catch (IllegalArgumentException ignored) {
                // fall through
            }
        }
        return "redirect:" + fallback;
    }
}
