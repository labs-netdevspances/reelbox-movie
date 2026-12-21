package com.reelbox.service;

/** A rental action broke a business rule; the message is shown to the user. */
public class RentalException extends RuntimeException {
    public RentalException(String message) { super(message); }
}
