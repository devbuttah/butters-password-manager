package com.butters.passwordmanager.service;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

public class PasswordGeneratorService {
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    private static final String SYMBOLS = "!@#$%^&*()-_=+[]{};:,.?/";

    private final SecureRandom random = new SecureRandom();

    public String generate(int length, boolean includeLower, boolean includeUpper, boolean includeDigits, boolean includeSymbols) {
        List<String> pools = new ArrayList<>();
        if (includeLower) {
            pools.add(LOWER);
        }
        if (includeUpper) {
            pools.add(UPPER);
        }
        if (includeDigits) {
            pools.add(DIGITS);
        }
        if (includeSymbols) {
            pools.add(SYMBOLS);
        }

        if (pools.isEmpty()) {
            throw new IllegalArgumentException("At least one character set must be enabled.");
        }
        if (length < pools.size()) {
            throw new IllegalArgumentException("Length must be at least " + pools.size() + " for selected character sets.");
        }

        StringBuilder allChars = new StringBuilder();
        for (String pool : pools) {
            allChars.append(pool);
        }

        List<Character> generated = new ArrayList<>();
        for (String pool : pools) {
            generated.add(pool.charAt(random.nextInt(pool.length())));
        }

        while (generated.size() < length) {
            generated.add(allChars.charAt(random.nextInt(allChars.length())));
        }

        for (int i = generated.size() - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char tmp = generated.get(i);
            generated.set(i, generated.get(j));
            generated.set(j, tmp);
        }

        StringBuilder password = new StringBuilder(length);
        for (char c : generated) {
            password.append(c);
        }
        return password.toString();
    }
}
