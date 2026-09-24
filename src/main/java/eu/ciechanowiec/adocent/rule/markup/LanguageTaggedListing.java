package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Block;
import eu.ciechanowiec.adocent.api.BlockOrigin;
import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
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
    public List<Finding> findings(Document document) {
        return document.body()
            .blocks()
            .stream()
            .filter(block -> block.origin().flatMap(BlockOrigin::style).filter("source"::equals).isPresent())
            .flatMap(block -> finding(block).stream())
            .toList();
    }

    private static Optional<Finding> finding(Block block) {
        if (block.languageTag().filter(tag -> !tag.isBlank()).isEmpty()) {
            return Optional.of(Finding.at(block, "Source block declares no nonblank language tag"));
        }
        return block.origin().flatMap(BlockOrigin::language).filter(fact -> !fact.supported()).map(
            fact -> Finding.at(
                block, "Source language '%s' is unsupported by the selected %s highlighter"
                    .formatted(fact.language(), fact.highlighter())
            )
        );
    }
}
