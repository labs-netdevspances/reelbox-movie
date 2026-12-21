package com.reelbox.domain;

import jakarta.persistence.*;

/** Which actor plays which character in which movie. */
@Entity
@Table(name = "movie_cast", uniqueConstraints = @UniqueConstraint(columnNames = {"movie_id", "actor_id"}))
public class MovieCast {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "movie_id")
    private Movie movie;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private Actor actor;

    @Column(name = "character_name", length = 120)
    private String characterName;

    @Column(name = "billing_order", nullable = false)
    private int billingOrder;

    protected MovieCast() {}

    public MovieCast(Movie movie, Actor actor, String characterName, int billingOrder) {
        this.movie = movie;
        this.actor = actor;
        this.characterName = characterName;
        this.billingOrder = billingOrder;
    }

    public Long getId() { return id; }
    public Movie getMovie() { return movie; }
    public Actor getActor() { return actor; }
    public String getCharacterName() { return characterName; }
    public int getBillingOrder() { return billingOrder; }
}
