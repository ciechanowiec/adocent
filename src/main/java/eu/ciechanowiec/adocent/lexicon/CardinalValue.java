package eu.ciechanowiec.adocent.lexicon;

import java.math.BigDecimal;
import java.math.BigInteger;
import tools.jackson.databind.JsonNode;

/**
 * The contribution of a lexical entry to a cardinal expression.
 *
 * @param value      the exact nonnegative contribution
 * @param kind       the declared composition role
 * @param standalone whether a coefficient may be absent
 */
public record CardinalValue(BigInteger value, String kind, boolean standalone) {

    static CardinalValue read(JsonNode entry) {
        JsonNode value = entry.get("value");
        JsonNode kind = entry.get("kind");
        JsonNode standalone = entry.get("standalone");
        return new CardinalValue(
            new BigDecimal(value.toString()).toBigIntegerExact(), kind.asString(), standalone.asBoolean()
        );
    }
}
