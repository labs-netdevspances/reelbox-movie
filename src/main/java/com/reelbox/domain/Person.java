package com.reelbox.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Shared columns of actors and directors. */
@MappedSuperclass
public abstract class Person {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(name = "birth_date")
    private LocalDate birthDate;

    @Column(length = 60)
    private String nationality;

    @Column(length = 2000)
    private String bio;

    @Column(name = "photo_url", length = 500)
    private String photoUrl;

    protected Person() {}

    protected Person(String name) { this.name = name; }

    /** Up to two initials, for the avatar placeholder. */
    public String getInitials() {
        StringBuilder sb = new StringBuilder();
        for (String part : name.trim().split("\\s+")) {
            if (!part.isEmpty() && sb.length() < 2) sb.append(Character.toUpperCase(part.charAt(0)));
        }
        return sb.toString();
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getNationality() { return nationality; }
    public void setNationality(String nationality) { this.nationality = nationality; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
}
