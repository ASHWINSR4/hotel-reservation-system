package com.hotel.reservation.audit;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.hotel.reservation.common.config.HotelProperties;

/** The read-only audit log page. Only admins reach /admin/** (see SecurityConfig). */
@Controller
class AuditLogController {

    private final AuditService audit;
    private final ZoneId hotelZone;

    AuditLogController(AuditService audit, HotelProperties hotel) {
        this.audit = audit;
        String zone = hotel.getTimeZone();
        this.hotelZone = zone == null || zone.isBlank() ? ZoneOffset.UTC : ZoneId.of(zone);
    }

    @GetMapping("/admin/audit")
    String show(@RequestParam(name = "page", defaultValue = "0") int page, Model model) {
        // Times are shown in the hotel's local time (PRD 3.6).
        DateTimeFormatter time = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss", Locale.ENGLISH)
                .withZone(hotelZone);
        Page<Row> rows = audit.latest(page).map(e -> new Row(time.format(e.getTimestamp()), e.getActorEmail(),
                e.getActorUserId(), e.getAction().getLabel(), e.getEntityType(), e.getEntityId(), e.getDetails()));
        model.addAttribute("rows", rows);
        model.addAttribute("zone", hotelZone.getId());
        return "audit-log";
    }

    /** One table row, ready to display. */
    record Row(String time, String actorEmail, Long actorUserId, String action, String entityType, Long entityId,
            String details) {
    }
}
