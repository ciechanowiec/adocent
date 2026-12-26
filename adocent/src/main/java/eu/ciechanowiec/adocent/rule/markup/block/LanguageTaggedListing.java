package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupBlockMessage;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a missing source language or a tag unsupported by its assessed selected engine.
 *
 * <p>Native source style establishes code intent independently from listing delimiters. The native
 * parse also owns attribute resolution and precedence. Selected-engine membership is independent
 * evidence, and neither fact proves successful highlighting or syntactically valid code.
 */
record LanguageTaggedListing() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("LanguageTaggedListing");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return parsed.facts()
            .blocks()
            .stream()
            .filter(read -> read.origin().style().filter("source"::equals).isPresent())
            .flatMap(read -> finding(read, parsed.document().language()).stream())
            .toList();
    }

    private static Optional<Finding> finding(NativeBlock read, Language language) {
        Block block = read.block();
        WordingCatalog catalog = WordingCatalog.carried();
        if (block.languageTag().filter(tag -> !tag.isBlank()).isEmpty()) {
            return Optional.of(Finding.at(block, catalog.text(MarkupBlockMessage.UNTAGGED_LISTING, language)));
        }
        return read.origin().language().filter(fact -> !fact.supported()).map(
            fact -> Finding.at(
                block, catalog.formatted(
                    MarkupBlockMessage.UNSUPPORTED_LANGUAGE, language, fact.language(), fact.highlighter()
                )
            )
        );
    }
}
