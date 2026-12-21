package com.reelbox.config;

import com.reelbox.domain.*;
import com.reelbox.repo.*;
import com.reelbox.service.LateFees;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads the sample catalog (22 movies with cast and directors) when the database is empty, plus demo users,
 * rentals, payments and reviews. Turn off with reelbox.seed.enabled=false or reelbox.seed.demo-data=false.
 */
@Component
@Order(1)
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String FEATURED_TITLE = "Forrest Gump";

    record Sample(String title, int year, String director, String mpaa, int runtime, String imdb, String language,
                  String country, List<String> genres, List<String> cast, String tagline, String description) {}

    private static final List<Sample> SAMPLES = List.of(
            new Sample("The Shawshank Redemption", 1994, "Frank Darabont", "R", 142, "9.3", "English", "USA",
                    List.of("Drama"),
                    List.of("Tim Robbins", "Andy Dufresne", "Morgan Freeman", "Ellis 'Red' Redding", "Bob Gunton", "Warden Norton"),
                    "Fear can hold you prisoner. Hope can set you free.",
                    "A banker sentenced to life in prison forms an enduring friendship and quietly works toward redemption."),
            new Sample("The Godfather", 1972, "Francis Ford Coppola", "R", 175, "9.2", "English", "USA",
                    List.of("Crime", "Drama"),
                    List.of("Marlon Brando", "Vito Corleone", "Al Pacino", "Michael Corleone", "James Caan", "Sonny Corleone"),
                    "An offer you can't refuse.",
                    "The aging patriarch of a crime dynasty hands control of his empire to his reluctant youngest son."),
            new Sample("The Dark Knight", 2008, "Christopher Nolan", "PG-13", 152, "9.0", "English", "USA",
                    List.of("Action", "Crime", "Drama"),
                    List.of("Christian Bale", "Bruce Wayne / Batman", "Heath Ledger", "The Joker", "Aaron Eckhart", "Harvey Dent"),
                    "Why so serious?",
                    "Batman faces a criminal mastermind who pushes Gotham City into chaos."),
            new Sample("Pulp Fiction", 1994, "Quentin Tarantino", "R", 154, "8.9", "English", "USA",
                    List.of("Crime", "Drama"),
                    List.of("John Travolta", "Vincent Vega", "Samuel L. Jackson", "Jules Winnfield", "Uma Thurman", "Mia Wallace"),
                    "Just because you are a character doesn't mean you have character.",
                    "Interlocking stories of mobsters, boxers and small-time crooks in Los Angeles."),
            new Sample("Inception", 2010, "Christopher Nolan", "PG-13", 148, "8.8", "English", "USA",
                    List.of("Action", "Sci-Fi", "Thriller"),
                    List.of("Leonardo DiCaprio", "Dom Cobb", "Joseph Gordon-Levitt", "Arthur", "Elliot Page", "Ariadne"),
                    "Your mind is the scene of the crime.",
                    "A thief who steals secrets through shared dreams is offered a chance to plant an idea instead."),
            new Sample("The Matrix", 1999, "The Wachowskis", "R", 136, "8.7", "English", "USA",
                    List.of("Action", "Sci-Fi"),
                    List.of("Keanu Reeves", "Neo", "Laurence Fishburne", "Morpheus", "Carrie-Anne Moss", "Trinity"),
                    "Welcome to the Real World.",
                    "A hacker discovers that reality is a simulation and joins the rebellion against its machine overlords."),
            new Sample("Forrest Gump", 1994, "Robert Zemeckis", "PG-13", 142, "8.8", "English", "USA",
                    List.of("Drama", "Romance"),
                    List.of("Tom Hanks", "Forrest Gump", "Robin Wright", "Jenny Curran", "Gary Sinise", "Lt. Dan Taylor"),
                    "The world will never be the same once you've seen it through the eyes of Forrest Gump.",
                    "A kind-hearted man from Alabama witnesses and shapes decades of American history."),
            new Sample("Spirited Away", 2001, "Hayao Miyazaki", "PG", 125, "8.6", "Japanese", "Japan",
                    List.of("Animation", "Fantasy", "Family"),
                    List.of("Rumi Hiiragi", "Chihiro (voice)", "Miyu Irino", "Haku (voice)"),
                    null,
                    "A young girl wanders into a world of spirits and must work in a bathhouse to free her parents."),
            new Sample("Parasite", 2019, "Bong Joon Ho", "R", 132, "8.5", "Korean", "South Korea",
                    List.of("Drama", "Thriller"),
                    List.of("Song Kang-ho", "Kim Ki-taek", "Choi Woo-shik", "Kim Ki-woo", "Park So-dam", "Kim Ki-jung"),
                    "Act like you own the place.",
                    "A poor family schemes its way into the household of a wealthy one, with unexpected consequences."),
            new Sample("Interstellar", 2014, "Christopher Nolan", "PG-13", 169, "8.7", "English", "USA",
                    List.of("Adventure", "Drama", "Sci-Fi"),
                    List.of("Matthew McConaughey", "Cooper", "Anne Hathaway", "Brand", "Jessica Chastain", "Murph"),
                    "Mankind was born on Earth. It was never meant to die here.",
                    "Explorers travel through a wormhole in search of a new home for humanity."),
            new Sample("Toy Story", 1995, "John Lasseter", "G", 81, "8.3", "English", "USA",
                    List.of("Animation", "Comedy", "Family"),
                    List.of("Tom Hanks", "Woody (voice)", "Tim Allen", "Buzz Lightyear (voice)"),
                    "The adventure takes off!",
                    "A cowboy doll feels threatened when a flashy space-ranger toy becomes his owner's favourite."),
            new Sample("Jurassic Park", 1993, "Steven Spielberg", "PG-13", 127, "8.2", "English", "USA",
                    List.of("Adventure", "Sci-Fi"),
                    List.of("Sam Neill", "Dr. Alan Grant", "Laura Dern", "Dr. Ellie Sattler", "Jeff Goldblum", "Dr. Ian Malcolm"),
                    "An adventure 65 million years in the making.",
                    "A theme park of cloned dinosaurs goes catastrophically wrong during a preview tour."),
            new Sample("Titanic", 1997, "James Cameron", "PG-13", 194, "7.9", "English", "USA",
                    List.of("Drama", "Romance"),
                    List.of("Leonardo DiCaprio", "Jack Dawson", "Kate Winslet", "Rose DeWitt Bukater"),
                    "Nothing on Earth could come between them.",
                    "Two young people from different classes fall in love aboard the ill-fated ocean liner."),
            new Sample("The Silence of the Lambs", 1991, "Jonathan Demme", "R", 118, "8.6", "English", "USA",
                    List.of("Crime", "Thriller"),
                    List.of("Jodie Foster", "Clarice Starling", "Anthony Hopkins", "Dr. Hannibal Lecter"),
                    "To enter the mind of a killer she must challenge the mind of a madman.",
                    "An FBI trainee seeks the help of an imprisoned psychiatrist to catch a serial killer."),
            new Sample("Get Out", 2017, "Jordan Peele", "R", 104, "7.8", "English", "USA",
                    List.of("Horror", "Thriller"),
                    List.of("Daniel Kaluuya", "Chris Washington", "Allison Williams", "Rose Armitage"),
                    "Just because you're invited, doesn't mean you're welcome.",
                    "A young man's weekend visit to his girlfriend's family estate turns increasingly sinister."),
            new Sample("Mad Max: Fury Road", 2015, "George Miller", "R", 120, "8.1", "English", "Australia",
                    List.of("Action", "Adventure", "Sci-Fi"),
                    List.of("Tom Hardy", "Max Rockatansky", "Charlize Theron", "Imperator Furiosa"),
                    "What a lovely day.",
                    "In a post-apocalyptic wasteland, a drifter and a rebel warrior flee a tyrant across the desert."),
            new Sample("La La Land", 2016, "Damien Chazelle", "PG-13", 128, "8.0", "English", "USA",
                    List.of("Drama", "Musical", "Romance"),
                    List.of("Ryan Gosling", "Sebastian", "Emma Stone", "Mia"),
                    "Here's to the fools who dream.",
                    "A jazz pianist and an aspiring actress fall in love while chasing their dreams in Los Angeles."),
            new Sample("The Grand Budapest Hotel", 2014, "Wes Anderson", "R", 99, "8.1", "English", "USA",
                    List.of("Comedy"),
                    List.of("Ralph Fiennes", "M. Gustave", "Tony Revolori", "Zero Moustafa"),
                    null,
                    "A legendary concierge and his lobby boy are caught up in the theft of a priceless painting."),
            new Sample("Gladiator", 2000, "Ridley Scott", "R", 155, "8.5", "English", "USA",
                    List.of("Action", "Drama"),
                    List.of("Russell Crowe", "Maximus", "Joaquin Phoenix", "Commodus"),
                    "A hero will rise.",
                    "A betrayed Roman general fights his way through the arena to avenge his family."),
            new Sample("Finding Nemo", 2003, "Andrew Stanton", "G", 100, "8.2", "English", "USA",
                    List.of("Animation", "Family", "Adventure"),
                    List.of("Albert Brooks", "Marlin (voice)", "Ellen DeGeneres", "Dory (voice)"),
                    null,
                    "An overprotective clownfish crosses the ocean to find his captured son."),
            new Sample("Superbad", 2007, "Greg Mottola", "R", 113, "7.6", "English", "USA",
                    List.of("Comedy"),
                    List.of("Jonah Hill", "Seth", "Michael Cera", "Evan"),
                    null,
                    "Two inseparable high-school friends try to make the most of their last weeks before graduation."),
            new Sample("The Conjuring", 2013, "James Wan", "R", 112, "7.5", "English", "USA",
                    List.of("Horror"),
                    List.of("Vera Farmiga", "Lorraine Warren", "Patrick Wilson", "Ed Warren"),
                    null,
                    "Paranormal investigators help a family terrorized by a dark presence in their farmhouse.")
    );

    private final MovieRepository movies;
    private final GenreRepository genres;
    private final DirectorRepository directors;
    private final ActorRepository actors;
    private final UserRepository users;
    private final RentalRepository rentals;
    private final PaymentRepository payments;
    private final ReviewRepository reviews;
    private final WishlistRepository wishlist;
    private final PasswordEncoder encoder;
    private final LateFees fees;
    private final boolean enabled;
    private final boolean demoData;

    public DataSeeder(MovieRepository movies, GenreRepository genres, DirectorRepository directors,
                      ActorRepository actors, UserRepository users, RentalRepository rentals,
                      PaymentRepository payments, ReviewRepository reviews, WishlistRepository wishlist,
                      PasswordEncoder encoder, LateFees fees,
                      @Value("${reelbox.seed.enabled:true}") boolean enabled,
                      @Value("${reelbox.seed.demo-data:true}") boolean demoData) {
        this.movies = movies;
        this.genres = genres;
        this.directors = directors;
        this.actors = actors;
        this.users = users;
        this.rentals = rentals;
        this.payments = payments;
        this.reviews = reviews;
        this.wishlist = wishlist;
        this.encoder = encoder;
        this.fees = fees;
        this.enabled = enabled;
        this.demoData = demoData;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled) return;
        if (movies.count() == 0) {
            seedCatalog();
            log.info("Seeded {} movies, {} actors, {} directors, {} genres",
                    movies.count(), actors.count(), directors.count(), genres.count());
        }
        if (demoData && users.count() == 0) {
            seedDemo();
            log.info("Demo accounts: admin@example.com / Admin123!, staff@example.com / Staff123!, "
                    + "jane@example.com / Customer123!, john@example.com / Customer123! (has an overdue rental)");
        }
    }

    private void seedCatalog() {
        Map<String, Genre> genreCache = new HashMap<>();
        Map<String, Director> directorCache = new HashMap<>();
        Map<String, Actor> actorCache = new HashMap<>();
        for (Sample s : SAMPLES) {
            Movie m = new Movie();
            m.setTitle(s.title());
            m.setReleaseYear(s.year());
            m.setMpaaRating(s.mpaa());
            m.setRuntimeMinutes(s.runtime());
            m.setImdbRating(new BigDecimal(s.imdb()));
            m.setLanguage(s.language());
            m.setCountry(s.country());
            m.setTagline(s.tagline());
            m.setDescription(s.description());
            m.setDailyRate(rateFor(s.year()));
            m.setTotalCopies(3);
            m.setPosterUrl(posterFor(s.title()));
            m.setFeatured(s.title().equals(FEATURED_TITLE));
            m.setDirector(directorCache.computeIfAbsent(s.director(), n -> directors.save(new Director(n))));
            for (String g : s.genres()) m.getGenres().add(genreCache.computeIfAbsent(g, n -> genres.save(new Genre(n))));
            for (int i = 0; i + 1 < s.cast().size(); i += 2) {
                Actor a = actorCache.computeIfAbsent(s.cast().get(i), n -> actors.save(new Actor(n)));
                m.getCast().add(new MovieCast(m, a, s.cast().get(i + 1), i / 2));
            }
            movies.save(m);
        }
    }

    private void seedDemo() {
        user("admin@example.com", "Ada", "Admin", Role.ADMIN, "Admin123!");
        user("staff@example.com", "Sam", "Staff", Role.STAFF, "Staff123!");
        User jane = user("jane@example.com", "Jane", "Doe", Role.CUSTOMER, "Customer123!");
        User john = user("john@example.com", "John", "Smith", Role.CUSTOMER, "Customer123!");
        if (rentals.count() > 0) return;

        // history spread over several months, for the revenue chart
        rental(jane, "Inception", 120, 3, 2, true);
        rental(jane, "The Matrix", 90, 3, 5, true);        // late, paid
        rental(jane, "Parasite", 60, 5, 4, true);
        rental(john, "The Dark Knight", 75, 3, 3, true);
        rental(john, "Toy Story", 40, 2, 2, true);
        rental(john, "Gladiator", 20, 3, 6, false);        // late, fee unpaid
        rental(jane, "Interstellar", 2, 7, null, true);    // active
        rental(jane, "La La Land", 1, 3, null, true);      // active
        rental(john, "Get Out", 10, 3, null, true);        // overdue

        review(jane, "Inception", 5, "Mind-bending. Watched it twice in one rental!");
        review(jane, "The Matrix", 4, "Still holds up.");
        review(john, "The Dark Knight", 5, "Best superhero movie ever made.");
        review(john, "Toy Story", 4, "A classic for the whole family.");
        wishlist.save(new WishlistItem(jane, movie("Spirited Away")));
    }

    private int demoCount = 0;

    private void rental(User u, String title, int daysAgo, int days, Integer returnedAfter, boolean paidFee) {
        demoCount++;
        Movie m = movie(title);
        LocalDateTime rented = fees.now().minusDays(daysAgo);
        Rental r = new Rental(u, m, rented, days);
        if (returnedAfter != null) {
            r.setReturnedAt(rented.plusDays(returnedAfter));
            r.setLateFee(fees.computeLateFee(r, null));
            r.setLateFeePaid(paidFee || r.getLateFee().signum() == 0);
        }
        rentals.save(r);
        payments.save(new Payment(u, r, r.getRentalFee(), PaymentKind.RENTAL, PaymentMethod.CARD,
                "RNT-DEMO-%04d".formatted(demoCount), rented));
        if (r.isReturned() && r.getLateFee().signum() > 0 && r.isLateFeePaid()) {
            payments.save(new Payment(u, r, r.getLateFee(), PaymentKind.LATE_FEE, PaymentMethod.CARD,
                    "FEE-DEMO-%04d".formatted(demoCount), r.getReturnedAt()));
        }
    }

    private void review(User u, String title, int stars, String text) {
        Review r = new Review(u, movie(title));
        r.setRating(stars);
        r.setComment(text);
        reviews.save(r);
    }

    private User user(String email, String first, String last, Role role, String password) {
        return users.findByEmailIgnoreCase(email).orElseGet(() -> {
            User u = new User(email, first, last, role);
            u.setPasswordHash(encoder.encode(password));
            return users.save(u);
        });
    }

    private Movie movie(String title) {
        return movies.findAll().stream().filter(m -> m.getTitle().equals(title)).findFirst().orElseThrow();
    }

    private static BigDecimal rateFor(int year) {
        if (year >= 2015) return new BigDecimal("3.99");
        if (year >= 2005) return new BigDecimal("2.99");
        return new BigDecimal("1.99");
    }

    /** URL of the bundled poster for a sample movie, if one ships with the app. */
    static String posterFor(String title) {
        String slug = title.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("(^-|-$)", "");
        for (String ext : List.of("jpg", "png", "webp")) {
            if (new ClassPathResource("static/posters/" + slug + "." + ext).exists()) return "/posters/" + slug + "." + ext;
        }
        return null;
    }
}
