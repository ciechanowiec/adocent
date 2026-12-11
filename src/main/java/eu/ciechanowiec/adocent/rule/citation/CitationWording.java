package eu.ciechanowiec.adocent.rule.citation;

import eu.ciechanowiec.adocent.document.bibliography.CitedItem;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.wording.LocatorForm;
import eu.ciechanowiec.adocent.wording.LocatorToken;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import eu.ciechanowiec.adocent.wording.WrittenTerm;
import java.util.List;
import java.util.stream.Stream;

/**
 * Requires inference prefixes and recognized locator words in the document language.
 */
record CitationWording() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return CitationReading.rule("Wording");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return new CitationReading(parsed).footnotes().stream().filter(CitedFootnote::citation)
            .flatMap(note -> findings(note, parsed.document().language())).toList();
    }

    private static Stream<Finding> findings(CitedFootnote note, Language language) {
        Stream<Finding> prefix = WordingCatalog.carried().prefix(MarkerWording.INFERENCE, note.body().stripLeading())
            .flatMap(written -> new WrittenTerm(MarkerWording.INFERENCE, written).problem(language)).map(note::found)
            .stream();
        return Stream.concat(prefix, note.items().stream().flatMap(item -> locator(note, item, language)));
    }

    private static Stream<Finding> locator(CitedFootnote note, CitedItem item, Language language) {
        return item.locator().stream().flatMap(
            locator -> LocatorForm.read(locator).stream()
                .flatMap(located -> finding(note, item, located, language))
        );
    }

    private static Stream<Finding> finding(
        CitedFootnote note, CitedItem item, LocatorToken located, Language language
    ) {
        return located.term().problem(language).map(
            message -> note.found(
                message, item.locatorOffset().orElseThrow() + located.offset(), located.term().written().length()
            )
        ).stream();
    }
}
