package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupCodeMessage;
import eu.ciechanowiec.adocent.facts.parse.DescriptionTerm;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Rejects a description list term that opens a monospaced span without closing it.
 *
 * <p>A description list ends its term at the first pair of colons, so a term holding an unclosed
 * monospaced span has its span split across the term and the description. Neither half carries a
 * pair of delimiters, so both render their backticks as characters and the monospacing is lost.
 * Escaping the colons, or writing the whole term as one closed span, keeps the term whole.
 *
 * <p>Only a term established by the native parse is checked. Any double colons displayed inside
 * an ordinary paragraph or numbered item cannot supply a description-list term.
 */
record SplitCodeDlist() implements BuiltInCheck {

    private static final char DELIMITER = '`';

    private static final int PAIR = 2;

    @Override
    public RuleId id() {
        return MarkupReading.rule("SplitCodeDlist");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Set<Integer> excluded = new MarkupReading(parsed).excluded();
        String message = WordingCatalog.carried().text(MarkupCodeMessage.SPLIT_TERM, parsed.document().language());
        return parsed.facts().structure().descriptionTerms().stream()
            .filter(term -> !excluded.contains(term.position()))
            .filter(SplitCodeDlist::split)
            .map(term -> new Finding(term.delimiter(), message, Optional.empty()))
            .toList();
    }

    private static boolean split(DescriptionTerm term) {
        return term.text().chars().filter(character -> character == DELIMITER).count() % PAIR == 1;
    }
}
