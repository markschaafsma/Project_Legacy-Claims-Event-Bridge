package com.portfolio.claimsconsumer.web;

public class ClaimNotFoundException extends RuntimeException {
    public ClaimNotFoundException(String claimNumber) {
        super("No claim found with claim number: " + claimNumber);
    }
}
