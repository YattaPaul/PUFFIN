package io.github.yattapaul.puffin.server.web;

/** Throwaway class without tests, for the evidence of PUFFIN-11 AK-2. */
class GreetingFormatter {

    String format(String name) {
        if (name == null || name.isBlank()) {
            return "Hello";
        }
        String trimmed = name.trim();
        return "Hello, " + trimmed;
    }
}
