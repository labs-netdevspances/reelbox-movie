package com.reelbox.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "directors")
public class Director extends Person {

    protected Director() {}

    public Director(String name) { super(name); }
}
