package com.ashley.ceconomy.api.security;

/**
 * Describes why access to a secured CEconomy block is being requested.
 * Optional integrations can use the action to grant members day-to-day access
 * while reserving higher-level operations for their own owner/administrator.
 */
public enum SecurityAction {
    USE,
    CONFIGURE,
    BREAK,
    EXTEND_NETWORK
}
