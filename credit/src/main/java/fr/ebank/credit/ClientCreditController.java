package fr.ebank.credit;

import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/credits")
@PreAuthorize("hasRole('client')")
class ClientCreditController {
    private final CreditService credits;

    ClientCreditController(CreditService credits) {
        this.credits = credits;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CreditRequest submit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreditRequest.Submission body) {
        return credits.submit(jwt.getSubject(), CreditRequest.Channel.ANGULAR, body);
    }

    @GetMapping
    public List<CreditRequest> list(@AuthenticationPrincipal Jwt jwt) {
        return credits.forClient(jwt.getSubject());
    }

    @GetMapping("/{reference}")
    public CreditRequest one(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID reference) {
        return credits.forClient(jwt.getSubject(), reference);
    }
}
