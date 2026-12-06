package com.hotel.reservation.user.security;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import com.hotel.reservation.audit.AuditAction;
import com.hotel.reservation.audit.AuditService;
import com.hotel.reservation.user.model.UserProfile;
import com.hotel.reservation.user.repository.UserRepository;

/**
 * Records successful and failed sign-ins from Spring Security's events. The credentials in the event
 * are never read.
 */
@Component
public class SignInAuditListener {

    private static final String ENTITY = "UserProfile";

    private final AuditService audit;
    private final UserRepository users;

    public SignInAuditListener(AuditService audit, UserRepository users) {
        this.audit = audit;
        this.users = users;
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication().getPrincipal() instanceof AppUserDetails user) {
            audit.record(AuditAction.SIGN_IN_SUCCEEDED, user.getUserId(), user.getUsername(), ENTITY,
                    user.getUserId(), "Signed in with email and password");
        }
    }

    /**
     * Nobody proved who they are, so there is no actor id. The affected record is the account that
     * was tried, if there is one.
     */
    @EventListener
    public void onFailure(AbstractAuthenticationFailureEvent event) {
        String typed = event.getAuthentication().getName();
        Long accountId = users.findByEmail(UserProfile.normalise(typed)).map(UserProfile::getId).orElse(null);
        String reason = event.getException() instanceof DisabledException
                ? "Account is deactivated"
                : "Sign-in was refused";
        audit.record(AuditAction.SIGN_IN_FAILED, null, typed, accountId == null ? null : ENTITY, accountId, reason);
    }
}
