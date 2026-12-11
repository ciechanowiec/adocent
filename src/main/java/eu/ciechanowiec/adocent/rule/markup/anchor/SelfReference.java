package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.MarkupMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a cross-reference to the heading of the section the reference stands in.
 *
 * <p>A reader following such a link arrives where they already were. The link therefore navigates
 * nowhere while promising a destination, and the section's own name is written as plain text instead.
 * A reference to a concept defined inside the same section is a different thing and stays: it points
 * at a definition rather than at the section the reader is reading.
 */
record SelfReference() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("SelfReference");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SectionAnchors sections = SectionAnchors.of(parsed);
        ReferenceTargets targets = new ReferenceTargets(parsed);
        return MarkupReferences.of(parsed).allTargets().stream()
            .filter(
                reference -> targets.resolve(reference.occurrence())
                    .filter(ReferenceTarget::local)
                    .filter(target -> sections.naming(reference.position()).contains(target.identifier()))
                    .isPresent()
            ).map(reference -> finding(reference, parsed.document().language())).toList();
    }

    private static Finding finding(ReferenceMark reference, Language language) {
        return new Finding(
            reference.span(),
            WordingCatalog.carried().formatted(MarkupMessage.OWN_SECTION, language, reference.target()),
            Optional.empty()
        );
    }
}
