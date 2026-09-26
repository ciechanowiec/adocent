package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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
            )
            .map(ExplicitAnchors::finding).toList();
    }

    private static Finding finding(ReferenceMark reference) {
        return new Finding(
            reference.span(),
            "Reference to an identifier the renderer generated from a heading, "
                + "which retitling that heading breaks without a word of warning",
            Optional.empty()
        );
    }
}
