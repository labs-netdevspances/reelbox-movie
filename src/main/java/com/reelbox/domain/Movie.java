package com.reelbox.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Formula;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.*;
import java.util.stream.Collectors;

@Entity
@Table(name = "movies", indexes = {@Index(columnList = "title"), @Index(columnList = "release_year")})
public class Movie {

    public static final List<String> MPAA_RATINGS = List.of("G", "PG", "PG-13", "R", "NC-17", "NR");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "release_year")
    private Integer releaseYear;

    @Column(name = "release_date")
    private LocalDate releaseDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "director_id")
    private Director director;

    @Column(length = 255)
    private String tagline;

    @Column(length = 2000)
    private String description;

    @Column(name = "runtime_minutes")
    private Integer runtimeMinutes;

    @Column(name = "mpaa_rating", length = 10)
    private String mpaaRating;

    /** IMDb-style score, 0.0 to 10.0. */
    @Column(name = "imdb_rating", precision = 3, scale = 1)
    private BigDecimal imdbRating;

    @Column(length = 40)
    private String language = "English";

    @Column(length = 60)
    private String country;

    @Column(name = "poster_url", length = 500)
    private String posterUrl;

    @Column(name = "daily_rate", nullable = false, precision = 8, scale = 2)
    private BigDecimal dailyRate = new BigDecimal("2.99");

    @Column(name = "total_copies", nullable = false)
    private int totalCopies = 1;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /** Shown in the home-page spotlight. Only one movie is featured at a time. */
    @Column(name = "is_featured", nullable = false)
    private boolean featured;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @ManyToMany
    @JoinTable(name = "movie_genres",
            joinColumns = @JoinColumn(name = "movie_id"),
            inverseJoinColumns = @JoinColumn(name = "genre_id"))
    @OrderBy("name ASC")
    private Set<Genre> genres = new LinkedHashSet<>();

    @OneToMany(mappedBy = "movie", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("billingOrder ASC")
    private List<MovieCast> cast = new ArrayList<>();

    // Computed by the database each time the movie is loaded, so lists and sorts stay one query.
    @Formula("(select count(*) from rentals r where r.movie_id = id and r.returned_at is null)")
    private int rentedCopies;

    @Formula("(select count(*) from rentals r where r.movie_id = id)")
    private int rentalCount;

    @Formula("(select avg(cast(rv.rating as decimal(4,2))) from reviews rv where rv.movie_id = id)")
    private Double averageRating;

    @Formula("(select count(*) from reviews rv where rv.movie_id = id)")
    private int reviewCount;

    public Movie() {}

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }

    // ---- derived values used by the pages
    public int getAvailableCopies() { return Math.max(totalCopies - rentedCopies, 0); }
    public boolean isAvailable() { return active && getAvailableCopies() > 0; }
    public int getStockPercent() { return totalCopies == 0 ? 0 : Math.round(100f * getAvailableCopies() / totalCopies); }

    public Double getAverageRatingRounded() {
        return averageRating == null ? null : Math.round(averageRating * 10) / 10.0;
    }

    public String getGenreNames() {
        return genres.stream().map(Genre::getName).sorted().collect(Collectors.joining(", "));
    }

    public String getFirstGenre() {
        return genres.stream().map(Genre::getName).sorted().findFirst().orElse(null);
    }

    public String getRuntimeLabel() {
        return runtimeMinutes == null ? null : (runtimeMinutes / 60) + "h " + (runtimeMinutes % 60) + "m";
    }

    /** Hue for the coloured placeholder of a movie without a poster. */
    public long getPosterHue() { return id == null ? 0 : (id * 47) % 360; }

    // ---- accessors
    public Long getId() { return id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer releaseYear) { this.releaseYear = releaseYear; }
    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate releaseDate) { this.releaseDate = releaseDate; }
    public Director getDirector() { return director; }
    public void setDirector(Director director) { this.director = director; }
    public String getTagline() { return tagline; }
    public void setTagline(String tagline) { this.tagline = tagline; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getRuntimeMinutes() { return runtimeMinutes; }
    public void setRuntimeMinutes(Integer runtimeMinutes) { this.runtimeMinutes = runtimeMinutes; }
    public String getMpaaRating() { return mpaaRating; }
    public void setMpaaRating(String mpaaRating) { this.mpaaRating = mpaaRating; }
    public BigDecimal getImdbRating() { return imdbRating; }
    public void setImdbRating(BigDecimal imdbRating) { this.imdbRating = imdbRating; }
    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String posterUrl) { this.posterUrl = posterUrl; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal dailyRate) { this.dailyRate = dailyRate; }
    public int getTotalCopies() { return totalCopies; }
    public void setTotalCopies(int totalCopies) { this.totalCopies = totalCopies; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean featured) { this.featured = featured; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public Set<Genre> getGenres() { return genres; }
    public List<MovieCast> getCast() { return cast; }
    public int getRentedCopies() { return rentedCopies; }
    public int getRentalCount() { return rentalCount; }
    public Double getAverageRating() { return averageRating; }
    public int getReviewCount() { return reviewCount; }
}
