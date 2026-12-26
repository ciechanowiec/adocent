package eu.ciechanowiec.adocent.notation;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * The signature vocabulary and grammar of one officially documented court family.
 */
public final class CourtRepertory {

    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    private static final Map<String, String> VOCABULARIES = Map.of(
        "symbol", "symbols", "seat", "seats", "suffix", "suffixes"
    );

    private static final List<String> UPPERCASE_PARTS = List.of("division", "sequence", "courtcode");

    private final JsonNode definition;

    private final Pattern candidates;

    CourtRepertory(JsonNode definition) {
        this.definition = definition;
        this.candidates = this.candidateGrammar();
    }

    /**
     * Gives the family identity.
     *
     * @return the stable family identity
     */
    public String id() {
        return this.definition.get("id").asString();
    }

    /**
     * Gives the legal order to which the family belongs.
     *
     * @return polish or eu
     */
    public String legalOrder() {
        return this.definition.get("legalOrder").asString();
    }

    /**
     * Gives the symbols in their official capitalization.
     *
     * @return the closed symbol list
     */
    public List<String> symbols() {
        return this.words("symbols");
    }

    /**
     * Checks whether an issuing body belongs to this grammar.
     *
     * @param issuer the issuing body's name
     * @return whether this family describes it
     */
    public boolean covers(CharSequence issuer) {
        String name = SPACES.matcher(issuer).replaceAll(" ").strip();
        return Pattern.compile(
            this.definition.get("issuerPattern").asString(), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        ).matcher(name).matches();
    }

    /**
     * Builds the signature grammar from the catalog's closed vocabulary.
     *
     * @return the signature pattern, without case folding
     */
    public Pattern pattern() {
        return Pattern.compile(this.grammar(RomanNumeral.grammar()));
    }

    /**
     * Recognizes official parts with case folding while leaving a missing year visible to style checks.
     *
     * <p>Every text a document reads for signatures is scanned with the grammar of every family, so the
     * grammar is compiled once, with the family, rather than for each text.
     *
     * @return the bounded candidate grammar
     */
    public Pattern candidates() {
        return this.candidates;
    }

    private Pattern candidateGrammar() {
        String grammar = this.grammar("[IVXLCDM]+").replace("(?<year>/[0-9]{2})", "(?<year>/[0-9]{2})?")
            .replace("(?<join>/)", "(?<join>[ /])");
        return Pattern.compile(
            "(?<![\\p{L}\\p{N}_/.-])(?:" + grammar + ")(?![\\p{L}\\p{N}_/-]|\\.[\\p{L}\\p{N}_])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
        );
    }

    String canonical(MatchResult match) {
        StringBuilder canonical = new StringBuilder(match.group());
        match.namedGroups().keySet().stream().filter(key -> match.start(key) >= 0)
            .sorted(Comparator.comparingInt((String key) -> match.start(key)).reversed())
            .forEach(
                key -> canonical.replace(
                    match.start(key) - match.start(), match.end(key) - match.start(), this.part(key, match.group(key))
                )
            );
        return canonical.toString();
    }

    private String part(String key, String written) {
        return Optional.ofNullable(VOCABULARIES.get(key))
            .map(field -> official(this.words(field), written)).orElseGet(() -> uncatalogued(key, written));
    }

    private static String uncatalogued(String key, String written) {
        if (UPPERCASE_PARTS.contains(key)) {
            return written.toUpperCase(Locale.ROOT);
        }
        return "join".equals(key) ? "/" : written;
    }

    private static String official(List<String> values, String written) {
        return values.stream().filter(value -> value.equalsIgnoreCase(written)).findFirst().orElseThrow();
    }

    private String grammar(String roman) {
        String grammar = this.definition.get("grammar").asString();
        return grammar.replace("{roman}", roman).replace("{symbol}", "(?<symbol>" + alternatives(this.symbols()) + ")")
            .replace("{seat}", "(?<seat>" + alternatives(this.words("seats")) + ")")
            .replace("{suffix}", "(?<suffix>" + alternatives(this.words("suffixes")) + ")")
            .replace("{year}", "(?<year>/[0-9]{2})")
            .replace("{space}", "(?:\\h+|\\h*\\R\\h*)(?!\\h*\\R)");
    }

    private static String alternatives(List<String> words) {
        return PolishLegalNotation.alternatives(
            words.stream()
                .sorted(Comparator.comparingInt(String::length).reversed()).toList()
        );
    }

    private List<String> words(String key) {
        return this.definition.get(key).valueStream().map(JsonNode::asString).toList();
    }
}
