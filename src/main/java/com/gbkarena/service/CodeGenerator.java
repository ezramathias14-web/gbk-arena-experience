package com.gbkarena.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/** Pembuat kode acak yang mudah dibaca (tanpa huruf/angka yang mirip seperti O/0, I/1). */
@Component
public class CodeGenerator {

    private static final char[] ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".toCharArray();
    private final SecureRandom random = new SecureRandom();

    public String random(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET[random.nextInt(ALPHABET.length)]);
        }
        return sb.toString();
    }
}
