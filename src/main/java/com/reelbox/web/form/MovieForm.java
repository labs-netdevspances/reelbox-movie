package com.reelbox.web.form;

import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class MovieForm {
    @NotBlank(message = "Required") @Size(max = 200) private String title;
    @Min(value = 1888, message = "Too early") @Max(value = 2100, message = "Too late") private Integer releaseYear;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate releaseDate;
    @Size(max = 255) private String tagline;
    @Size(max = 2000) private String description;
    @Min(value = 1, message = "At least 1 minute") @Max(1000) private Integer runtimeMinutes;
    private String mpaaRating = "PG-13";
    @DecimalMin(value = "0.0", message = "0 to 10") @DecimalMax(value = "10.0", message = "0 to 10") private BigDecimal imdbRating;
    @Size(max = 40) private String language = "English";
    @Size(max = 60) private String country;
    @Size(max = 500) @Pattern(regexp = "^$|^(https://|/).*", message = "Use an https:// URL or a /posters/... path")
    private String posterUrl;
    @NotNull(message = "Required") @DecimalMin(value = "0.00", message = "Can't be negative") private BigDecimal dailyRate = new BigDecimal("2.99");
    @NotNull(message = "Required") @Min(value = 0, message = "Can't be negative") private Integer totalCopies = 3;
    private boolean active = true;
    private boolean featured;
    private Long directorId;
    @Size(max = 120) private String newDirector;
    private List<Long> genreIds = new ArrayList<>();
    /** One "Actor | Character" per line. */
    private String castText;

    public String getTitle() { return title; }
    public void setTitle(String v) { title = v; }
    public Integer getReleaseYear() { return releaseYear; }
    public void setReleaseYear(Integer v) { releaseYear = v; }
    public LocalDate getReleaseDate() { return releaseDate; }
    public void setReleaseDate(LocalDate v) { releaseDate = v; }
    public String getTagline() { return tagline; }
    public void setTagline(String v) { tagline = v; }
    public String getDescription() { return description; }
    public void setDescription(String v) { description = v; }
    public Integer getRuntimeMinutes() { return runtimeMinutes; }
    public void setRuntimeMinutes(Integer v) { runtimeMinutes = v; }
    public String getMpaaRating() { return mpaaRating; }
    public void setMpaaRating(String v) { mpaaRating = v; }
    public BigDecimal getImdbRating() { return imdbRating; }
    public void setImdbRating(BigDecimal v) { imdbRating = v; }
    public String getLanguage() { return language; }
    public void setLanguage(String v) { language = v; }
    public String getCountry() { return country; }
    public void setCountry(String v) { country = v; }
    public String getPosterUrl() { return posterUrl; }
    public void setPosterUrl(String v) { posterUrl = v; }
    public BigDecimal getDailyRate() { return dailyRate; }
    public void setDailyRate(BigDecimal v) { dailyRate = v; }
    public Integer getTotalCopies() { return totalCopies; }
    public void setTotalCopies(Integer v) { totalCopies = v; }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; }
    public boolean isFeatured() { return featured; }
    public void setFeatured(boolean v) { featured = v; }
    public Long getDirectorId() { return directorId; }
    public void setDirectorId(Long v) { directorId = v; }
    public String getNewDirector() { return newDirector; }
    public void setNewDirector(String v) { newDirector = v; }
    public List<Long> getGenreIds() { return genreIds; }
    public void setGenreIds(List<Long> v) { genreIds = v == null ? new ArrayList<>() : v; }
    public String getCastText() { return castText; }
    public void setCastText(String v) { castText = v; }
}
