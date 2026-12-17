package io.github.yattapaul.puffin.server.auth;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.security.MessageDigest;

/** Throwaway class for the evidence of PUFFIN-11 AK-3: every line is tested, one branch is not. */
class SetupCodeCheck {

    static final int MAX_FAILED_ATTEMPTS = 5;

    boolean accepts(String expected, String given, int failedAttempts) {
        if (failedAttempts >= MAX_FAILED_ATTEMPTS || given == null) {
            return false;
        }
        return MessageDigest.isEqual(expected.getBytes(UTF_8), given.getBytes(UTF_8));
    }
}
