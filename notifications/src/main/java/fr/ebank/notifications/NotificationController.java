package fr.ebank.notifications;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('client')")
class NotificationController {
    private final NotificationStore notifications;

    NotificationController(NotificationStore notifications) {
        this.notifications = notifications;
    }

    @GetMapping("/api/notifications")
    public List<NotificationStore.Notification> list(@AuthenticationPrincipal Jwt jwt) {
        return notifications.forClient(jwt.getSubject());
    }
}
