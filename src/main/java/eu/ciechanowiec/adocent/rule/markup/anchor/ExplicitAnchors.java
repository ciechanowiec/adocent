package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Requires an authored anchor for a reference resolving to a generated native section identifier.
 */
record ExplicitAnchors() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("ExplicitAnchors");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ReferenceTargets targets = new ReferenceTargets(parsed);
        return MarkupReferences.of(parsed).allTargets().stream()
            .filter(
                reference -> targets.resolve(reference.occurrence())
                    .filter(target -> target.local() && !target.explicit()).isPresent()
            ).map(reference -> new Finding(reference.span(), message(parsed), Optional.empty())).toList();
    }

    private static String message(ParsedDocument parsed) {
        return WordingCatalog.carried().text(MarkupMessage.GENERATED_IDENTIFIER, parsed.document().language());
    }
}
