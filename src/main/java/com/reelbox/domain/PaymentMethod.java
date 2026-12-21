package com.reelbox.domain;

public enum PaymentMethod {
    CARD("Credit / debit card"), PAYPAL("PayPal"), CASH("Cash at pickup");

    private final String label;

    PaymentMethod(String label) { this.label = label; }

    public String getLabel() { return label; }
}
