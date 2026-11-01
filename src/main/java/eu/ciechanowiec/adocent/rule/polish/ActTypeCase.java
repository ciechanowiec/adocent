package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Common legal forms and proper title heads follow the case declared in the shared source catalog.
 */
record ActTypeCase() implements BuiltInCheck {

    private static final Pattern ADDRESS = Pattern.compile(
        "(?<![A-Za-z0-9])(?:link:|(?:https?|ftp|irc|file|mailto):)[^\\s\\[]*\\["
    );

    @Override
    public RuleId id() {
        return PolishChecks.rule("ActTypeCase");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        List<ActOccurrence> introductions = new ActOccurrences(parsed).all().stream()
            .filter(occurrence -> occurrence.introduction().isPresent()).toList();
        return LegalReferenceWording.in(parsed).stream().flatMap(wording -> findings(wording, introductions))
            .distinct().toList();
    }

    private static Stream<Finding> findings(LegalReferenceWording wording, List<ActOccurrence> introductions) {
        ActTitles titles = new ActTitles(wording.text());
        return titles.heads().stream().filter(
            head -> titles.title(head) || introductions.stream()
                .filter(occurrence -> occurrence.wording().equals(wording))
                .anyMatch(occurrence -> occurrence.introduction().orElseThrow().start() == head.first().start())
        ).flatMap(head -> finding(wording, head).stream());
    }

    private static Optional<Finding> finding(LegalReferenceWording wording, ActHeadSpan head) {
        String written = head.first().group();
        boolean upper = head.head().proper() || opening(visible(wording, head.first().start()));
        String first = written.substring(0, 1);
        String canonical = (upper ? first.toUpperCase(Locale.ROOT) : first.toLowerCase(Locale.ROOT)) + written
            .substring(1);
        return written.equals(canonical) ? Optional.empty() : Optional.of(
            new Finding(
                wording.span(head.first().start(), head.first().end()),
                "Write '%s' instead of '%s' as the act title head".formatted(canonical, written), Optional.of(canonical)
            )
        );
    }

    /*
     * A link shows its label and never its address, so the address and the bracket opening the label
     * are not text before the label's first word. Every other masked character, such as code, still
     * stands before it.
     */
    private static String visible(LegalReferenceWording wording, int end) {
        String written = wording.source().raw().substring(wording.offset(), wording.offset() + end);
        StringBuilder shown = new StringBuilder(wording.text().substring(0, end));
        ADDRESS.matcher(written).results().toList().reversed()
            .forEach(address -> shown.delete(address.start(), address.end()));
        return shown.toString();
    }

    private static boolean opening(String prefix) {
        boolean beginning = prefix.matches("(?U)[=*.\\s]*");
        boolean afterSentence = prefix.matches("(?Us).*[.!?]\\s*") && !new ActAbbreviationCandidate(prefix).endsHere();
        return beginning || afterSentence;
    }
}
