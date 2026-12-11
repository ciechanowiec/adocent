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
 * Requires explicit nonblank text for non-section references and rejects blank links.
 *
 * <p>A section supplies its title consistently. For every other anchor, the fallback is the reference
 * text the anchor declares, or the raw identifier when it declares none, and renderers disagree about
 * whether to surround that fallback with square brackets. A reference to a non-section anchor
 * therefore writes portable reader-facing text inside the brackets of the {@code xref} macro.
 */
record AnchorReferenceText() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("AnchorReferenceText");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ReferenceTargets targets = new ReferenceTargets(parsed);
        return MarkupReferences.of(parsed).allTargets().stream()
            .filter(
                reference -> targets.resolve(reference.occurrence()).filter(target -> missingText(reference, target))
                    .isPresent()
            ).map(reference -> finding(reference, parsed.document().language())).toList();
    }

    private static boolean missingText(ReferenceMark reference, ReferenceTarget target) {
        boolean missing = reference.empty() && target.heading().isEmpty();
        return reference.blank() || missing;
    }

    private static Finding finding(ReferenceMark reference, Language language) {
        MarkupMessage message = reference.blank() ? MarkupMessage.BLANK_LINK_TEXT : MarkupMessage.MISSING_LINK_TEXT;
        return new Finding(
            reference.span(), WordingCatalog.carried().formatted(message, language, reference.target()),
            Optional.empty()
        );
    }
}
