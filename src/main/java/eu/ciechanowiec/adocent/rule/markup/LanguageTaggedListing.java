package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.NativeBlock;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
            .flatMap(read -> finding(read).stream())
            .toList();
    }

    private static Optional<Finding> finding(NativeBlock read) {
        Block block = read.block();
        if (block.languageTag().filter(tag -> !tag.isBlank()).isEmpty()) {
            return Optional.of(Finding.at(block, "Source block declares no nonblank language tag"));
        }
        return read.origin().language().filter(fact -> !fact.supported()).map(
            fact -> Finding.at(
                block, "Source language '%s' is unsupported by the selected %s highlighter"
                    .formatted(fact.language(), fact.highlighter())
            )
        );
    }
}
