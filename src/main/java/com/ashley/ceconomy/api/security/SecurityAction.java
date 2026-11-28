package com.ashley.ceconomy.api.security;

/** Describes why access to a secured CEconomy block is being requested. */
public enum SecurityAction {
    USE,
    CONFIGURE,
    BREAK,
    EXTEND_NETWORK
}
