package com.hotel.reservation.audit;

/** What happened. Stored by name, so never rename or remove a value that has been used. */
public enum AuditAction {
    SIGN_IN_SUCCEEDED("Signed in"),
    SIGN_IN_FAILED("Sign-in failed"),
    CUSTOMER_REGISTERED("Customer registered"),
    PASSWORD_RESET_REQUESTED("Password reset requested");

    private final String label;

    AuditAction(String label) {
        this.label = label;
    }

    /** Wording shown on the audit log page. */
    public String getLabel() {
        return label;
    }
}
