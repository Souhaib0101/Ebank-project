package net.montaki.ebankbot.credit;

import java.util.Map;
import tools.jackson.databind.JsonNode;

interface CreditTools {
    JsonNode call(String name, Map<String, Object> arguments);

    class Failure extends RuntimeException {
        final int status;

        Failure(int status) {
            super("Credit tool returned status " + status);
            this.status = status;
        }
    }
}
