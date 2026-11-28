package com.ashley.ceconomy.api.security;

/** A tri-state result returned by an optional external security provider. */
public enum SecurityDecision {
    PASS,
    ALLOW,
    DENY
}
