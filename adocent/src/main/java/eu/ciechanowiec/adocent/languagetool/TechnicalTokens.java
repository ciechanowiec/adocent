package eu.ciechanowiec.adocent.languagetool;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.languagetool.rules.RuleMatch;
import org.languagetool.rules.spelling.SpellingCheckRule;

/**
 * A sentence whose slash-joined technical tokens stand for opaque names during grammar analysis.
 *
 * <p>Each segment needs an uppercase letter and may contain digits. Complete-token boundaries keep
 * fractions, paths and mixed-case words outside this protection. Replacement names have exactly the
 * original UTF-16 length, so the reference projection can still restore every match's source span.
 * Only spelling objections wholly within a replacement are discarded. Grammar and surrounding
 * spelling remain subject to the ordinary finding pipeline.
 *
 * @param text   the sentence before technical tokens are replaced
 * @param tokens the complete technical occurrences in that sentence
 */
record TechnicalTokens(String text, List<MatchResult> tokens) {

    private static final String SEGMENT = "[A-Z0-9]*[A-Z][A-Z0-9]*";

    private static final Pattern JOINED = Pattern.compile(
        "(?<![\\p{L}\\p{N}\\p{M}_/\\\\.-])" + SEGMENT + "(?:/" + SEGMENT + ")+"
            + "(?![\\p{L}\\p{N}\\p{M}_/\\\\-]|\\.[\\p{L}\\p{N}_])"
    );

    private static final Pattern NAME = Pattern.compile("(?U)\\bQ[0-9a-z]+\\b");

    /**
     * Copies the recognized occurrences for the lifetime of this sentence.
     */
    TechnicalTokens {
        tokens = List.copyOf(tokens);
    }

    TechnicalTokens(String text) {
        this(text, JOINED.matcher(text).results().toList());
    }

    /**
     * Gives the same-length grammar reading, retaining the identity of repeated tokens.
     *
     * @return the sentence with technical tokens replaced by opaque names
     */
    String shown() {
        Map<String, String> names = this.names();
        StringBuilder shown = new StringBuilder(this.text());
        this.tokens().forEach(token -> shown.replace(token.start(), token.end(), names.get(token.group())));
        return shown.toString();
    }

    /**
     * Keeps every finding except a spelling objection to a synthetic name itself.
     *
     * @param match the upstream finding, before source coordinates are restored
     * @return whether the finding concerns authored wording or grammar
     */
    boolean keeps(RuleMatch match) {
        return !(match.getRule() instanceof SpellingCheckRule) || this.tokens().stream().noneMatch(
            token -> token.start() <= match.getFromPos() && match.getToPos() <= token.end()
        );
    }

    /**
     * Returns authored tokens to messages and suggestions after grammar filters have read the match.
     *
     * @param match the retained finding
     * @return the same finding with no synthetic names exposed to the author
     */
    RuleMatch restored(RuleMatch match) {
        Map<String, String> originals = this.names().entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));
        match.setMessage(original(match.getMessage(), originals));
        match.setSuggestedReplacements(
            match.getSuggestedReplacements().stream().map(suggestion -> original(suggestion, originals)).toList()
        );
        return match;
    }

    private Map<String, String> names() {
        List<String> terms = this.tokens().stream().map(MatchResult::group).distinct().toList();
        return terms.stream().collect(
            Collectors.toUnmodifiableMap(term -> term, term -> this.name(term, terms))
        );
    }

    private String name(String term, List<String> terms) {
        List<String> peers = terms.stream().filter(peer -> peer.length() == term.length()).toList();
        String written = this.text().toLowerCase(Locale.ROOT);
        return IntStream.iterate(0, index -> index + 1).mapToObj(index -> name(term.length(), index))
            .filter(candidate -> !written.contains(candidate.toLowerCase(Locale.ROOT)))
            .skip(peers.indexOf(term)).findFirst().orElseThrow();
    }

    private static String name(int length, int index) {
        String identity = Integer.toString(index, Character.MAX_RADIX);
        return "Q" + "0".repeat(length - identity.length() - 1) + identity;
    }

    private static String original(String text, Map<String, String> originals) {
        return NAME.matcher(text).replaceAll(
            match -> Matcher.quoteReplacement(originals.getOrDefault(match.group(), match.group()))
        );
    }
}
