package net.montaki.ebankbot.credit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class CreditConversationTest {
    @Test
    void submitsOnlyTheExactDraftAfterExplicitConfirmation() {
        var calls = new ArrayList<String>();
        String reference = UUID.randomUUID().toString();
        var json = new JsonMapper();
        var flow = new CreditConversation((name, values) -> {
            calls.add(name + ":" + values.get("telegramId"));
            assertThat(values.get("creditType")).isEqualTo("AUTO");
            return json.createObjectNode().put("reference", reference);
        }, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));

        flow.receive(42, "/credit");
        flow.receive(42, "1");
        flow.receive(42, "7500,25");
        var cancelled = flow.receive(42, "24");
        assertThat(calls).isEmpty();
        flow.receive(42, "/annuler");
        flow.confirm(42, cancelled.submissionId().toString());
        assertThat(calls).isEmpty();

        flow.receive(42, "/credit");
        flow.receive(42, "2");
        flow.receive(42, "2100,50");
        var current = flow.receive(42, "18");
        flow.confirm(43, current.submissionId().toString());
        flow.confirm(42, cancelled.submissionId().toString());
        flow.cancelDraft(42, cancelled.submissionId().toString());
        flow.receive(42, "oui");
        assertThat(calls).isEmpty();
        assertThat(flow.confirm(42, current.submissionId().toString()).text()).contains(reference);
        flow.confirm(42, current.submissionId().toString());
        assertThat(calls).containsExactlyElementsOf(List.of("submit_credit:42"));
    }
}
