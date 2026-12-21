package com.reelbox.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.Formula;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "actors")
public class Actor extends Person {

    @OneToMany(mappedBy = "actor")
    private List<MovieCast> credits = new ArrayList<>();

    @Formula("(select count(*) from movie_cast c where c.actor_id = id)")
    private int creditCount;

    protected Actor() {}

    public Actor(String name) { super(name); }

    public List<MovieCast> getCredits() { return credits; }
    public int getCreditCount() { return creditCount; }
}
