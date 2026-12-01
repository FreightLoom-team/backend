package com.truckingsystem.common;

public class EmailNotConfirmedException extends RuntimeException {
    public EmailNotConfirmedException() {
        super("Confirm your email before signing in");
    }
}
