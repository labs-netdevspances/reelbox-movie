package com.reelbox.domain;

public enum PaymentKind {
    RENTAL("Rental"), LATE_FEE("Late fee");

    private final String label;

    PaymentKind(String label) { this.label = label; }

    public String getLabel() { return label; }
}
