package com.hotel.reservation.audit;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Writes and reads the audit log (PRD 2.7). Entries are never updated or deleted. */
@Service
public class AuditService {

    static final int PAGE_SIZE = 20;

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}");

    private final AuditLogRepository entries;
    private final Clock clock;

    AuditService(AuditLogRepository entries, Clock clock) {
        this.entries = entries;
        this.clock = clock;
    }

    /**
     * Adds one entry. It joins the caller's transaction, so an entry is kept only if the change it
     * describes is kept.
     *
     * @param action      what happened (required)
     * @param actorUserId the signed-in or newly created user, or null if nobody proved who they are
     * @param actorEmail  that person's email, or the email they typed. Anything that is not shaped like
     *                    an email is dropped, because people sometimes type a password in that box.
     * @param entityType  kind of record affected, such as "UserProfile", or null
     * @param entityId    id of that record, or null
     * @param details     a short fixed description. Never pass passwords, hashes, tokens or card data.
     */
    @Transactional
    public void record(AuditAction action, Long actorUserId, String actorEmail, String entityType, Long entityId,
            String details) {
        Objects.requireNonNull(action, "action");
        entries.save(new AuditLog(
                // The column keeps microseconds.
                clock.instant().truncatedTo(ChronoUnit.MICROS),
                actorUserId,
                emailOrNull(actorEmail),
                action,
                truncate(entityType, AuditLog.ENTITY_TYPE_LENGTH),
                entityId,
                // Mask first, so cutting the text cannot leave part of a secret behind.
                truncate(AuditDetailsSanitizer.sanitize(details), AuditLog.DETAILS_LENGTH)));
    }

    /** One page of entries, newest first. Pages are numbered from 0; out-of-range numbers are clamped. */
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public Page<AuditLog> latest(int page) {
        int safePage = Math.max(0, Math.min(page, Integer.MAX_VALUE / PAGE_SIZE));
        // The id breaks ties between entries written at the same instant.
        Sort newestFirst = Sort.by(Sort.Direction.DESC, "timestamp", "id");
        return entries.findAll(PageRequest.of(safePage, PAGE_SIZE, newestFirst));
    }

    private static String emailOrNull(String value) {
        if (value == null) {
            return null;
        }
        String email = value.trim().toLowerCase(Locale.ROOT);
        return email.length() <= AuditLog.EMAIL_LENGTH && EMAIL.matcher(email).matches() ? email : null;
    }

    private static String truncate(String text, int max) {
        return text == null || text.length() <= max ? text : text.substring(0, max);
    }
}
