package com.gis.db;

/** A business rule was broken (entitlement exceeded, invalid supply period ...). The message is safe to show to the user. */
public class RequestRuleException extends Exception {
    private static final long serialVersionUID = 1L;

    public RequestRuleException(String message) {
        super(message);
    }
}
