package com.kanban;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Shortcuts for the three ways a request can be refused. */
public final class Errors {
    private Errors() {}

    /** A business rule was broken; the message is shown on the page. */
    public static class RuleException extends RuntimeException {
        public RuleException(String message) { super(message); }
    }

    public static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    public static ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    /** Returns the trimmed text, or refuses it if blank or too long. */
    public static String required(String value, String field, int max) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) throw new RuleException(field + " is required.");
        if (v.length() > max) throw new RuleException(field + " must be at most " + max + " characters.");
        return v;
    }
}
