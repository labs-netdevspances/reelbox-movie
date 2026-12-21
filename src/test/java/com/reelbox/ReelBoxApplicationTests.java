package com.reelbox;

import com.reelbox.config.AppUserDetails;
import com.reelbox.domain.*;
import com.reelbox.repo.*;
import com.reelbox.service.LateFees;
import com.reelbox.service.RentalException;
import com.reelbox.service.RentalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** End-to-end tests on an in-memory H2 database loaded with the sample catalog and demo accounts. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:reelbox-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@Transactional
class ReelBoxApplicationTests {

    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired MovieRepository movies;
    @Autowired RentalRepository rentals;
    @Autowired PaymentRepository payments;
    @Autowired WishlistRepository wishlist;
    @Autowired ReviewRepository reviews;
    @Autowired RentalService rentalService;
    @Autowired LateFees fees;

    User user(String email) {
        return users.findByEmailIgnoreCase(email).orElseThrow();
    }

    RequestPostProcessor as(String email) {
        return SecurityMockMvcRequestPostProcessors.user(AppUserDetails.of(user(email)));
    }

    Movie movie(String title) {
        return movies.findAll().stream().filter(m -> m.getTitle().equals(title)).findFirst().orElseThrow();
    }

    /** A customer with no rental history. */
    User newCustomer(String email) {
        User u = new User(email, "Test", "Customer", Role.CUSTOMER);
        u.setPasswordHash("{noop}x");
        return users.save(u);
    }

    // ------------------------------------------------------------------ public pages
    @Test
    void homeAndCatalogPagesRender() throws Exception {
        mvc.perform(get("/")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Forrest Gump")))   // the featured movie
                .andExpect(content().string(containsString("Top rated")));
        mvc.perform(get("/movies")).andExpect(status().isOk())
                .andExpect(content().string(containsString("22 movies")));
        for (String sort : List.of("title", "newest", "popular", "rating", "score", "price_asc", "price_desc", "bogus")) {
            mvc.perform(get("/movies").param("sort", sort)).andExpect(status().isOk());
        }
    }

    @Test
    void searchMatchesTitleDirectorAndActor() throws Exception {
        mvc.perform(get("/movies").param("q", "nolan"))          // director
                .andExpect(content().string(containsString("Inception")))
                .andExpect(content().string(containsString("3 movies")));
        mvc.perform(get("/movies").param("q", "Keanu"))          // actor
                .andExpect(content().string(containsString("The Matrix")))
                .andExpect(content().string(containsString("1 movie<")));
        mvc.perform(get("/movies").param("q", "zzzz-nothing"))
                .andExpect(content().string(containsString("No movies match")));
    }

    @Test
    void filtersCombine() throws Exception {
        mvc.perform(get("/movies").param("year", "1994").param("mpaa", "R"))
                .andExpect(content().string(containsString("Pulp Fiction")))
                .andExpect(content().string(not(containsString("Forrest Gump</div>"))));
        mvc.perform(get("/movies").param("min_score", "9.0"))
                .andExpect(content().string(containsString("3 movies")));
        mvc.perform(get("/movies").param("available", "1").param("genre", "1")).andExpect(status().isOk());
    }

    @Test
    void moviePersonAndErrorPages() throws Exception {
        Movie m = movie("The Matrix");
        mvc.perform(get("/movies/" + m.getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("Keanu Reeves")))
                .andExpect(content().string(containsString("Log in")));
        mvc.perform(get("/actors").param("q", "tom")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Tom Hanks")));
        Long actorId = m.getCast().get(0).getActor().getId();
        mvc.perform(get("/actors/" + actorId)).andExpect(status().isOk()).andExpect(content().string(containsString("as Neo")));
        mvc.perform(get("/directors/" + m.getDirector().getId())).andExpect(status().isOk())
                .andExpect(content().string(containsString("The Wachowskis")));
        mvc.perform(get("/movies/999999")).andExpect(status().isNotFound());
        mvc.perform(get("/healthz")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ok"));
    }

    @Test
    void archivedMovieIsHiddenFromCustomers() throws Exception {
        Movie m = movie("Superbad");
        m.setActive(false);
        mvc.perform(get("/movies/" + m.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/movies/" + m.getId()).with(as("staff@example.com"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Archived")));
    }

    // ------------------------------------------------------------------ auth
    @Test
    void registerLogsTheNewCustomerIn() throws Exception {
        mvc.perform(post("/auth/register").with(csrf())
                        .param("firstName", "Ann").param("lastName", "Lee").param("email", "Ann@Example.com")
                        .param("password", "Secret123!").param("confirm", "Secret123!"))
                .andExpect(redirectedUrl("/movies"));
        User ann = user("ann@example.com");
        assertThat(ann.getRole()).isEqualTo(Role.CUSTOMER);

        mvc.perform(post("/auth/register").with(csrf())
                        .param("firstName", "Ann").param("lastName", "Lee").param("email", "ann@example.com")
                        .param("password", "short").param("confirm", "other"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("already exists")))
                .andExpect(content().string(containsString("At least 8 characters")))
                .andExpect(content().string(containsString("Passwords must match")));
    }

    @Test
    void loginRedirectsByRoleAndRejectsBadPasswords() throws Exception {
        mvc.perform(formLogin("/auth/login").userParameter("email").user("jane@example.com").password("Customer123!"))
                .andExpect(redirectedUrl("/"));
        mvc.perform(formLogin("/auth/login").userParameter("email").user("staff@example.com").password("Staff123!"))
                .andExpect(redirectedUrl("/admin"));
        mvc.perform(formLogin("/auth/login").userParameter("email").user("jane@example.com").password("wrong"))
                .andExpect(redirectedUrl("/auth/login?error"));

        user("jane@example.com").setActive(false);
        mvc.perform(formLogin("/auth/login").userParameter("email").user("jane@example.com").password("Customer123!"))
                .andExpect(redirectedUrl("/auth/login?disabled"));
    }

    @Test
    void loginOnlyFollowsLocalNextLinks() throws Exception {
        mvc.perform(post("/auth/login").with(csrf()).param("email", "jane@example.com").param("password", "Customer123!")
                .param("next", "/account/wishlist")).andExpect(redirectedUrl("/account/wishlist"));
        mvc.perform(post("/auth/login").with(csrf()).param("email", "jane@example.com").param("password", "Customer123!")
                .param("next", "//evil.example.com")).andExpect(redirectedUrl("/"));
    }

    @Test
    void accessControl() throws Exception {
        mvc.perform(get("/rentals")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/auth/login"));
        mvc.perform(get("/admin").with(as("jane@example.com"))).andExpect(status().isForbidden());
        mvc.perform(get("/admin").with(as("staff@example.com"))).andExpect(status().isOk());

        Rental unpaid = rentals.findUnpaidFees(user("john@example.com")).get(0);
        mvc.perform(post("/admin/rentals/" + unpaid.getId() + "/waive").with(csrf()).with(as("staff@example.com")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/rentals/" + unpaid.getId() + "/waive").with(csrf()).with(as("admin@example.com")))
                .andExpect(status().is3xxRedirection());
        assertThat(unpaid.isFeeOutstanding()).isFalse();
        assertThat(unpaid.getLateFee()).isEqualByComparingTo("0");
    }

    @Test
    void postsWithoutCsrfTokenAreRejected() throws Exception {
        mvc.perform(post("/movies/" + movie("Inception").getId() + "/wishlist").with(as("jane@example.com")))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ renting
    @Test
    void checkoutRentsAndRecordsThePayment() throws Exception {
        User jane = user("jane@example.com");
        Movie m = movie("Inception");
        mvc.perform(get("/rentals/checkout/" + m.getId()).param("days", "4").with(as("jane@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("$11.96")));  // 4 x 2.99

        mvc.perform(post("/rentals/checkout/" + m.getId()).with(csrf()).with(as("jane@example.com"))
                        .param("days", "4").param("method", "PAYPAL"))
                .andExpect(redirectedUrl("/rentals"));
        Rental r = rentals.findFirstByUserAndMovieAndReturnedAtIsNull(jane, m).orElseThrow();
        assertThat(r.getRentalFee()).isEqualByComparingTo("11.96");
        assertThat(r.getDueAt()).isEqualTo(r.getRentedAt().plusDays(4));
        Payment p = payments.findByUserOrderByCreatedAtDesc(jane).get(0);
        assertThat(p.getKind()).isEqualTo(PaymentKind.RENTAL);
        assertThat(p.getMethod()).isEqualTo(PaymentMethod.PAYPAL);
        assertThat(p.getReference()).startsWith("RNT-");

        assertThatThrownBy(() -> rentalService.rent(jane, m.getId(), 2, PaymentMethod.CARD))
                .isInstanceOf(RentalException.class).hasMessageContaining("already renting");
        mvc.perform(get("/rentals").with(as("jane@example.com"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Inception")))
                .andExpect(content().string(containsString("3 of 5 rental slots used")));
    }

    @Test
    void rentalRulesAreEnforced() {
        User john = user("john@example.com");   // overdue rental and an unpaid fee
        assertThatThrownBy(() -> rentalService.rent(john, movie("Inception").getId(), 3, PaymentMethod.CARD))
                .hasMessageContaining("overdue");

        User fresh = newCustomer("fresh@example.com");
        Long id = movie("Inception").getId();
        assertThatThrownBy(() -> rentalService.rent(fresh, id, 0, PaymentMethod.CARD)).hasMessageContaining("between 1 and 14");
        assertThatThrownBy(() -> rentalService.rent(fresh, id, 15, PaymentMethod.CARD)).hasMessageContaining("between 1 and 14");
        assertThatThrownBy(() -> rentalService.rent(fresh, id, 3, null)).hasMessageContaining("payment method");

        Movie archived = movie("Superbad");
        archived.setActive(false);
        assertThatThrownBy(() -> rentalService.rent(fresh, archived.getId(), 3, PaymentMethod.CARD))
                .hasMessageContaining("not available");
    }

    @Test
    void cannotRentMoreThanTheCopiesInStockOrTheActiveLimit() {
        Movie m = movie("Titanic");
        m.setTotalCopies(1);
        rentalService.rent(newCustomer("a@example.com"), m.getId(), 2, PaymentMethod.CARD);
        assertThatThrownBy(() -> rentalService.rent(newCustomer("b@example.com"), m.getId(), 2, PaymentMethod.CARD))
                .hasMessageContaining("all copies");

        User greedy = newCustomer("c@example.com");
        for (String t : List.of("The Godfather", "Pulp Fiction", "Toy Story", "Jurassic Park", "Gladiator")) {
            rentalService.rent(greedy, movie(t).getId(), 2, PaymentMethod.CARD);
        }
        assertThatThrownBy(() -> rentalService.rent(greedy, movie("Finding Nemo").getId(), 2, PaymentMethod.CARD))
                .hasMessageContaining("at most 5");
    }

    @Test
    void lateFeeCountsEveryStartedDayAfterTheGracePeriod() {
        User u = newCustomer("late@example.com");
        Movie m = movie("Get Out");
        LocalDateTime now = fees.now();

        Rental withinGrace = new Rental(u, m, now.minusDays(3).minusMinutes(30), 3);   // 30 min late
        assertThat(fees.daysLate(withinGrace)).isZero();

        Rental late = new Rental(u, m, now.minusDays(5).minusHours(3), 3);             // 2 days 3 hours late
        assertThat(fees.daysLate(late)).isEqualTo(3);
        assertThat(fees.computeLateFee(late, now)).isEqualByComparingTo("4.50");       // 3 x 1.50
        assertThat(fees.status(late)).isEqualTo("overdue");
    }

    @Test
    void lateReturnThenPayTheFee() throws Exception {
        User u = newCustomer("returner@example.com");
        Rental r = rentals.save(new Rental(u, movie("Parasite"), fees.now().minusDays(4).minusHours(2), 3));
        payments.save(new Payment(u, r, r.getRentalFee(), PaymentKind.RENTAL, PaymentMethod.CARD, "RNT-TEST-1", r.getRentedAt()));

        mvc.perform(post("/rentals/" + r.getId() + "/return").with(csrf()).with(as("returner@example.com")))
                .andExpect(redirectedUrl("/rentals/" + r.getId() + "/pay"));
        assertThat(r.isReturned()).isTrue();
        assertThat(r.getLateFee()).isEqualByComparingTo("3.00");   // 1 day 1 hour after grace -> 2 days
        assertThat(rentalService.blocker(u)).get().asString().contains("unpaid late fees");

        mvc.perform(get("/rentals/" + r.getId() + "/pay").with(as("returner@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("$3.00")));
        mvc.perform(post("/rentals/" + r.getId() + "/pay").with(csrf()).with(as("returner@example.com"))
                .param("method", "CARD")).andExpect(redirectedUrl("/rentals"));
        assertThat(r.isFeeOutstanding()).isFalse();
        assertThat(rentalService.blocker(u)).isEmpty();
        assertThat(payments.findByUserOrderByCreatedAtDesc(u)).extracting(Payment::getKind).contains(PaymentKind.LATE_FEE);

        // someone else's rental looks like it doesn't exist
        mvc.perform(get("/rentals/" + r.getId() + "/pay").with(as("jane@example.com"))).andExpect(status().isNotFound());
    }

    @Test
    void onTimeReturnHasNoFee() throws Exception {
        User jane = user("jane@example.com");
        Rental active = rentals.findByUserAndReturnedAtIsNullOrderByDueAtAsc(jane).get(0);
        mvc.perform(post("/rentals/" + active.getId() + "/return").with(csrf()).with(as("jane@example.com")))
                .andExpect(redirectedUrl("/rentals"));
        assertThat(active.getLateFee()).isEqualByComparingTo("0");
        assertThat(active.isLateFeePaid()).isTrue();
        assertThatThrownBy(() -> rentalService.returnRental(active)).hasMessageContaining("already been returned");
    }

    // ------------------------------------------------------------------ reviews, wishlist, account
    @Test
    void onlyRentersCanReview() throws Exception {
        Movie notRented = movie("Titanic");
        mvc.perform(post("/movies/" + notRented.getId() + "/review").with(csrf()).with(as("jane@example.com"))
                .param("rating", "5")).andExpect(status().is3xxRedirection());
        assertThat(reviews.findByUserAndMovie(user("jane@example.com"), notRented)).isEmpty();

        Movie rented = movie("Parasite");
        mvc.perform(post("/movies/" + rented.getId() + "/review").with(csrf()).with(as("jane@example.com"))
                .param("rating", "4").param("comment", "  Brilliant  ")).andExpect(status().is3xxRedirection());
        Review r = reviews.findByUserAndMovie(user("jane@example.com"), rented).orElseThrow();
        assertThat(r.getRating()).isEqualTo(4);
        assertThat(r.getComment()).isEqualTo("Brilliant");

        mvc.perform(post("/reviews/" + r.getId() + "/delete").with(csrf()).with(as("john@example.com")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/reviews/" + r.getId() + "/delete").with(csrf()).with(as("jane@example.com")))
                .andExpect(status().is3xxRedirection());
        assertThat(reviews.findById(r.getId())).isEmpty();
    }

    @Test
    void wishlistToggles() throws Exception {
        User jane = user("jane@example.com");
        Movie m = movie("Jurassic Park");
        mvc.perform(post("/movies/" + m.getId() + "/wishlist").with(csrf()).with(as("jane@example.com")))
                .andExpect(redirectedUrl("/movies/" + m.getId()));
        assertThat(wishlist.existsByUserAndMovie(jane, m)).isTrue();
        mvc.perform(get("/account/wishlist").with(as("jane@example.com"))).andExpect(content().string(containsString("Jurassic Park")));
        mvc.perform(post("/movies/" + m.getId() + "/wishlist").with(csrf()).with(as("jane@example.com"))
                .param("next", "https://evil.example.com")).andExpect(redirectedUrl("/movies/" + m.getId()));
        assertThat(wishlist.existsByUserAndMovie(jane, m)).isFalse();
    }

    @Test
    void accountPages() throws Exception {
        mvc.perform(get("/account/profile").with(as("jane@example.com"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Personal details")));
        mvc.perform(get("/account/payments").with(as("jane@example.com"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("RNT-DEMO-")));
        mvc.perform(post("/account/profile").with(csrf()).with(as("jane@example.com"))
                .param("firstName", "Janet").param("lastName", "Doe").param("phone", "555"))
                .andExpect(redirectedUrl("/account/profile"));
        assertThat(user("jane@example.com").getFirstName()).isEqualTo("Janet");

        mvc.perform(post("/account/password").with(csrf()).with(as("jane@example.com"))
                .param("currentPassword", "wrong").param("newPassword", "NewPass123!").param("confirm", "NewPass123!"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Current password is incorrect")));
        mvc.perform(post("/account/password").with(csrf()).with(as("jane@example.com"))
                .param("currentPassword", "Customer123!").param("newPassword", "NewPass123!").param("confirm", "NewPass123!"))
                .andExpect(redirectedUrl("/account/profile"));
    }

    // ------------------------------------------------------------------ admin
    @Test
    void adminPagesRender() throws Exception {
        mvc.perform(get("/admin").with(as("staff@example.com"))).andExpect(status().isOk())
                .andExpect(content().string(containsString("Revenue, last 6 months")))
                .andExpect(content().string(containsString("Get Out")));   // overdue list
        for (String s : List.of("active", "overdue", "unpaid", "returned", "all")) {
            mvc.perform(get("/admin/rentals").param("status", s).with(as("staff@example.com"))).andExpect(status().isOk());
        }
        mvc.perform(get("/admin/rentals").param("status", "all").param("q", "john").with(as("staff@example.com")))
                .andExpect(content().string(containsString("Gladiator")));
        mvc.perform(get("/admin/movies").param("q", "nolan").with(as("staff@example.com")))
                .andExpect(content().string(containsString("Interstellar")));
        mvc.perform(get("/admin/users").param("role", "CUSTOMER").with(as("staff@example.com")))
                .andExpect(content().string(containsString("jane@example.com")));
        mvc.perform(get("/admin/users/" + user("john@example.com").getId()).with(as("staff@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Only admins can edit users")));
        mvc.perform(get("/admin/movies/new").with(as("staff@example.com"))).andExpect(status().isOk());
        mvc.perform(get("/admin/movies/" + movie("Inception").getId() + "/edit").with(as("staff@example.com")))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Leonardo DiCaprio | Dom Cobb")));
    }

    @Test
    void staffCreatesAMovieWithNewDirectorAndCast() throws Exception {
        mvc.perform(post("/admin/movies/new").with(csrf()).with(as("staff@example.com"))
                        .param("title", "Arrival").param("releaseYear", "2016").param("mpaaRating", "PG-13")
                        .param("dailyRate", "3.49").param("totalCopies", "2").param("active", "true")
                        .param("featured", "true").param("newDirector", "Denis  Villeneuve")
                        .param("genreIds", String.valueOf(movie("Interstellar").getGenres().iterator().next().getId()))
                        .param("castText", "Amy Adams | Louise Banks\nJeremy Renner | Ian Donnelly\namy adams | dup"))
                .andExpect(redirectedUrl("/admin/movies"));
        Movie arrival = movie("Arrival");
        assertThat(arrival.getDirector().getName()).isEqualTo("Denis Villeneuve");
        assertThat(arrival.getCast()).extracting(c -> c.getActor().getName()).containsExactly("Amy Adams", "Jeremy Renner");
        assertThat(arrival.getDailyRate()).isEqualByComparingTo(new BigDecimal("3.49"));
        movies.flush();
        assertThat(movies.findFirstByActiveTrueAndFeaturedTrue()).get().extracting(Movie::getTitle).isEqualTo("Arrival");

        mvc.perform(post("/admin/movies/new").with(csrf()).with(as("staff@example.com")).param("title", "")
                .param("dailyRate", "1").param("totalCopies", "1")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Required")));
    }

    @Test
    void editingKeepsCastAndProtectsRentedCopies() throws Exception {
        Movie m = movie("Interstellar");   // Jane is renting one copy
        mvc.perform(post("/admin/movies/" + m.getId() + "/edit").with(csrf()).with(as("staff@example.com"))
                        .param("title", "Interstellar").param("dailyRate", "2.99").param("totalCopies", "0")
                        .param("castText", "Matthew McConaughey | Cooper"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("copies are currently rented")));

        mvc.perform(post("/admin/movies/" + m.getId() + "/edit").with(csrf()).with(as("staff@example.com"))
                        .param("title", "Interstellar").param("dailyRate", "2.49").param("totalCopies", "4").param("active", "true")
                        .param("castText", "Matthew McConaughey | Cooper\nAnne Hathaway | Dr. Brand"))
                .andExpect(redirectedUrl("/admin/movies"));
        assertThat(m.getCast()).extracting(MovieCast::getCharacterName).containsExactly("Cooper", "Dr. Brand");
        assertThat(m.getTotalCopies()).isEqualTo(4);
    }

    @Test
    void archiveAndDeleteRules() throws Exception {
        Movie rentedBefore = movie("Inception");
        mvc.perform(post("/admin/movies/" + rentedBefore.getId() + "/toggle").with(csrf()).with(as("staff@example.com")))
                .andExpect(status().is3xxRedirection());
        assertThat(rentedBefore.isActive()).isFalse();

        mvc.perform(post("/admin/movies/" + rentedBefore.getId() + "/delete").with(csrf()).with(as("staff@example.com")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/movies/" + rentedBefore.getId() + "/delete").with(csrf()).with(as("admin@example.com")))
                .andExpect(redirectedUrl("/admin/movies"));
        assertThat(movies.findById(rentedBefore.getId())).isPresent();   // has rental history

        Movie neverRented = movie("The Conjuring");
        mvc.perform(post("/admin/movies/" + neverRented.getId() + "/delete").with(csrf()).with(as("admin@example.com")))
                .andExpect(redirectedUrl("/admin/movies"));
        assertThat(movies.findById(neverRented.getId())).isEmpty();
    }

    @Test
    void staffChecksInAndAdminManagesUsers() throws Exception {
        Rental overdue = rentals.findTop10ByReturnedAtIsNullAndDueAtBeforeOrderByDueAtAsc(fees.now()).get(0);
        mvc.perform(post("/admin/rentals/" + overdue.getId() + "/return").with(csrf()).with(as("staff@example.com")))
                .andExpect(status().is3xxRedirection());
        assertThat(overdue.isReturned()).isTrue();
        assertThat(overdue.getLateFee()).isPositive();

        User john = user("john@example.com");
        mvc.perform(post("/admin/users/" + john.getId()).with(csrf()).with(as("staff@example.com"))
                .param("firstName", "John").param("lastName", "Smith").param("role", "STAFF").param("active", "true"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/admin/users/" + john.getId()).with(csrf()).with(as("admin@example.com"))
                .param("firstName", "John").param("lastName", "Smith").param("role", "STAFF").param("_active", "on"))
                .andExpect(redirectedUrl("/admin/users/" + john.getId()));
        assertThat(john.getRole()).isEqualTo(Role.STAFF);
        assertThat(john.isActive()).isFalse();   // unchecked box disables the account

        User admin = user("admin@example.com");
        mvc.perform(post("/admin/users/" + admin.getId()).with(csrf()).with(as("admin@example.com"))
                .param("firstName", "Ada").param("lastName", "Admin").param("role", "CUSTOMER").param("active", "true"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("can&#39;t demote")));
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
    }
}
