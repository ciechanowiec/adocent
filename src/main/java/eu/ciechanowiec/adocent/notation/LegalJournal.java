package eu.ciechanowiec.adocent.notation;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * An official journal address grammar, including its historical form when declared.
 */
public final class LegalJournal {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern(
        "d MMMM uuuu", Locale.forLanguageTag("pl")
    )
        .withResolverStyle(ResolverStyle.STRICT);

    private final JsonNode definition;

    LegalJournal(JsonNode definition) {
        this.definition = definition;
    }

    /**
     * Gives the journal's stable identity.
     *
     * @return the journal identity
     */
    public String id() {
        return this.definition.get("id").asString();
    }

    /**
     * Gives the issuing legal order.
     *
     * @return polish or eu
     */
    public String legalOrder() {
        return this.definition.get("legalOrder").asString();
    }

    /**
     * Gives the grammar used to locate journal references in prose.
     *
     * @return the current and historical alternatives
     */
    public Pattern pattern() {
        String current = this.definition.get("regex").asString();
        Optional<String> legacy = Optional.ofNullable(this.definition.get("legacyRegex")).map(JsonNode::asString);
        return Pattern.compile(legacy.map(previous -> "(?:" + current + "|" + previous + ")").orElse(current));
    }

    /**
     * Checks a complete address, including the calendar date when it carries one.
     *
     * @param written the original address
     * @return whether the journal accepts it
     */
    public boolean accepts(CharSequence written) {
        Matcher matcher = this.pattern().matcher(written);
        return matcher.matches() && this.date(matcher);
    }

    /**
     * Recognizes the journal identity even when its address needs a notation repair.
     *
     * @param written the original source identifier
     * @return whether the identifier contains this journal's recognizable address
     */
    public boolean recognizes(CharSequence written) {
        return this.recognitionPattern().matcher(written).find();
    }

    /**
     * Gives the recognisable journal span even when its punctuation needs correction.
     *
     * @return the shared recognition grammar
     */
    public Pattern recognitionPattern() {
        return Pattern.compile(this.definition.get("recognitionRegex").asString());
    }

    private boolean date(Matcher matcher) {
        return Optional.ofNullable(this.definition.get("dateGroup"))
            .map(group -> validDate(matcher.group(group.asString()))).orElse(Boolean.TRUE);
    }

    private static boolean validDate(String written) {
        try {
            LocalDate.parse(written, DATE);
            return true;
        } catch (DateTimeException _) {
            return false;
        }
    }
}
