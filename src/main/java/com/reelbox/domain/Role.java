package com.reelbox.domain;

public enum Role {
    CUSTOMER, STAFF, ADMIN;

    public String label() {
        return name().toLowerCase();
    }
}
