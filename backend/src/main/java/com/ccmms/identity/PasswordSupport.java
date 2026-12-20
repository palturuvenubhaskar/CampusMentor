package com.ccmms.identity;

import java.security.SecureRandom;

public final class PasswordSupport {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String UPPER = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWER = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SPECIAL = "!@#$%&*";
    private static final String ALL = UPPER + LOWER + DIGITS + SPECIAL;

    private PasswordSupport() {
    }

    public static String generateTemporaryPassword() {
        while (true) {
            StringBuilder candidate = new StringBuilder(14);
            for (int i = 0; i < 14; i++) {
                candidate.append(ALL.charAt(RANDOM.nextInt(ALL.length())));
            }
            String password = candidate.toString();
            if (containsFrom(password, UPPER) && containsFrom(password, LOWER)
                    && containsFrom(password, DIGITS) && containsFrom(password, SPECIAL)) {
                return password;
            }
        }
    }

    public static boolean isStrong(String password) {
        if (password == null || password.length() < 10 || password.length() > 100) {
            return false;
        }
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (Character.isLetter(c)) {
                letter = true;
            } else if (Character.isDigit(c)) {
                digit = true;
            }
        }
        return letter && digit;
    }

    private static boolean containsFrom(String value, String alphabet) {
        for (int i = 0; i < value.length(); i++) {
            if (alphabet.indexOf(value.charAt(i)) >= 0) {
                return true;
            }
        }
        return false;
    }
}
