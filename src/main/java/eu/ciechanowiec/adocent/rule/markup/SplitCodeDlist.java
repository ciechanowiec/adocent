package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Rejects a description list term that opens a monospaced span without closing it.
 *
 * <p>A description list ends its term at the first pair of colons, so a term holding an unclosed
 * monospaced span has its span split across the term and the description. Neither half carries a
 * pair of delimiters, so both render their backticks as characters and the monospacing is lost.
 * Escaping the colons, or writing the whole term as one closed span, keeps the term whole.
 */
record SplitCodeDlist() implements BuiltInCheck {

    private static final Pattern TERM = Pattern.compile("^(.+?)::(?:\\s|$)");

    private static final char DELIMITER = '`';

    private static final int PAIR = 2;

    @Override
    public RuleId id() {
        return MarkupReading.rule("SplitCodeDlist");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        MarkupReading reading = new MarkupReading(parsed);
        Set<Integer> excluded = reading.excluded();
        return reading.prose()
            .stream()
            .filter(line -> !excluded.contains(line.number()))
            .flatMap(SplitCodeDlist::on)
            .toList();
    }

    private static Stream<Finding> on(MarkupLine line) {
        return TERM.matcher(line.text())
            .results()
            .map(match -> match.group(1))
            .filter(term -> term.chars().filter(character -> character == DELIMITER).count() % PAIR == 1)
            .map(
                term -> new Finding(
                    line.at(term.length() + 1),
                    "Description list term opens a monospaced span it never closes, so the span is split "
                        + "at the colons and both halves render their delimiters as characters",
                    Optional.empty()
                )
            );
    }
}
