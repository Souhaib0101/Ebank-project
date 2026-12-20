package fr.ebank.credit;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/advisor")
@PreAuthorize("hasRole('advisor')")
class AdvisorCreditController {
    private final CreditService credits;

    AdvisorCreditController(CreditService credits) {
        this.credits = credits;
    }

    @GetMapping("/credits")
    public List<CreditRequest> list() {
        return credits.all();
    }

    @PostMapping("/credits/{reference}/decision")
    public CreditRequest decide(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID reference,
                                @Valid @RequestBody CreditRequest.Ruling body) {
        return credits.decide(reference, jwt.getSubject(), body);
    }

    @GetMapping("/dashboard")
    public CreditRequest.Dashboard dashboard(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return credits.dashboard(from, to);
    }
}
