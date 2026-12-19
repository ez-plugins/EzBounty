package com.github.ezplugins.ezbounty.antiabuse;

/** Outcome of an anti-abuse check; {@link #messageKey()} is the {@code messages.yml} key for denials. */
public enum ClaimVerdict {
    ALLOWED(null),
    SAME_IP("claim-blocked-same-ip"),
    CONTRIBUTOR("claim-blocked-contributor"),
    REPEAT_KILL("claim-blocked-repeat-kill"),
    CLAIM_LIMIT("claim-blocked-limit");

    private final String messageKey;

    ClaimVerdict(String messageKey) {
        this.messageKey = messageKey;
    }

    public boolean isAllowed() {
        return this == ALLOWED;
    }

    /** Message key to show the killer, or {@code null} when allowed. */
    public String messageKey() {
        return messageKey;
    }
}
