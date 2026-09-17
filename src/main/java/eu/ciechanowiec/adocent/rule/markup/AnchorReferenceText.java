package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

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
    public List<Finding> findings(Document document) {
        MarkupReading reading = new MarkupReading(document);
        List<MarkupLine> lines = reading.lines();
        MarkupAnchors anchors = new MarkupAnchors(lines);
        Set<String> declared = new HashSet<>(anchors.ids());
        declared.addAll(reading.bibliography());
        Set<String> sections = SectionAnchors.of(lines).ids();
        return new MarkupReferences(lines).all()
            .stream()
            .filter(reference -> declared.contains(reference.target()))
            .filter(reference -> missingText(reference, sections))
            .map(AnchorReferenceText::finding)
            .toList();
    }

    private static boolean missingText(ReferenceMark reference, Set<String> sections) {
        boolean missing = reference.empty() && !sections.contains(reference.target());
        return reference.blank() || missing;
    }

    private static Finding finding(ReferenceMark reference) {
        String message = reference.blank()
            ? "Cross-reference to '%s' has whitespace-only link text; supply text or use [] for a section title"
            : "Cross-reference to non-section anchor '%s' requires explicit link text inside the brackets";
        return new Finding(reference.span(), message.formatted(reference.target()), Optional.empty());
    }
}
