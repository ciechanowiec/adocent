package eu.ciechanowiec.adocent.notation;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * An official journal address grammar, including its historical form when declared.
 */
public final class LegalJournal {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern(
        "d MMMM uuuu", Locale.forLanguageTag("pl")
    ).withResolverStyle(ResolverStyle.STRICT);

    private static final String ISSUER = "ISSUER";

    private static final String ISSUER_GROUP = "issuer";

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
     * Says whether the journal numbered its issues in earlier years, which its historical form records.
     *
     * @return whether the journal declares a historical form with an issue number
     */
    public boolean numbered() {
        return this.definition.has("legacyPattern");
    }

    /**
     * Gives the accepted address forms as author-facing symbolic examples.
     *
     * @return current, historical and additional publication forms, or one form per issuer of a journal
     *         family with a closed issuer list
     */
    public List<String> forms() {
        List<JournalIssuer> issuers = this.issuers();
        if (!issuers.isEmpty()) {
            String pattern = this.definition.get("pattern").asString();
            return issuers.stream().map(issuer -> pattern.replace(ISSUER, issuer.form())).toList();
        }
        return this.values("pattern", "legacyPattern").toList();
    }

    /**
     * Gives the accepted forms for one written address, narrowed to its issuer when a closed issuer list
     * names exactly one.
     *
     * @param written the recognized address as the author wrote it
     * @return the forms that would satisfy the address
     */
    public List<String> forms(CharSequence written) {
        Matcher match = this.recognitionPattern().matcher(written);
        List<JournalIssuer> named = match.matches() ? this.issuers().stream()
            .filter(issuer -> issuer.named(match.group(ISSUER_GROUP))).toList() : List.of();
        String pattern = this.definition.get("pattern").asString();
        return named.size() == 1 ? List.of(pattern.replace(ISSUER, named.getFirst().form())) : this.forms();
    }

    private List<JournalIssuer> issuers() {
        return Optional.ofNullable(this.definition.get("issuers")).stream().flatMap(JsonNode::valueStream)
            .map(issuer -> new JournalIssuer(issuer.get("form").asString(), issuer.get("name").asString())).toList();
    }

    /**
     * Checks a complete address, including the calendar date when it carries one.
     *
     * @param written the original address
     * @return whether the journal accepts it
     */
    public boolean accepts(CharSequence written) {
        return this.values("regex", "legacyRegex").map(Pattern::compile).map(pattern -> pattern.matcher(written))
            .anyMatch(matcher -> matcher.matches() && this.date(matcher));
    }

    /**
     * Repairs only an unambiguous form that retains every written address component.
     *
     * @param written the complete recognized address
     * @return its canonical spelling when no identifier or date must be inferred
     */
    public Optional<String> corrected(CharSequence written) {
        Matcher match = this.recognitionPattern().matcher(written);
        if (!match.matches()) {
            return Optional.empty();
        }
        List<String> candidates = this.definition.get("repairTemplates").valueStream().map(JsonNode::asString)
            .flatMap(template -> new JournalCorrection(match.toMatchResult(), this.issuers()).apply(template).stream())
            .filter(this::accepts).distinct().toList();
        return candidates.size() == 1 ? Optional.of(candidates.getFirst()) : Optional.empty();
    }

    private Stream<String> values(String current, String legacy) {
        Stream<String> original = Stream.concat(
            Stream.of(this.definition.get(current).asString()),
            Optional.ofNullable(this.definition.get(legacy)).stream().map(JsonNode::asString)
        );
        Stream<String> additional = Optional.ofNullable(this.definition.get("additionalForms")).stream()
            .flatMap(JsonNode::valueStream).map(form -> form.get(current).asString());
        return Stream.concat(original, additional);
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
