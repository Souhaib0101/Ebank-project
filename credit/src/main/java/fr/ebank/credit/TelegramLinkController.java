package fr.ebank.credit;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/telegram-link")
@PreAuthorize("hasRole('client')")
class TelegramLinkController {
    private final TelegramIdentity identity;

    TelegramLinkController(TelegramIdentity identity) {
        this.identity = identity;
    }

    @GetMapping
    public LinkState status(@AuthenticationPrincipal Jwt jwt) {
        return new LinkState(identity.linked(jwt.getSubject()));
    }

    @PostMapping("/code")
    @ResponseStatus(HttpStatus.CREATED)
    public TelegramIdentity.LinkCode code(@AuthenticationPrincipal Jwt jwt) {
        return identity.issue(jwt.getSubject());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(@AuthenticationPrincipal Jwt jwt) {
        identity.unlink(jwt.getSubject());
    }

    record LinkState(boolean linked) {}
}
