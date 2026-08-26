package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Rejects an empty-bracket reference to an anchor that declares no reference text.
 *
 * <p>The empty-bracket form takes its text from the target. A section supplies its title, and a
 * bibliography anchor supplies its bracketed identifier, but an anchor on a paragraph, a list item or
 * a word supplies nothing unless it declares a reference text of its own. Asciidoctor then renders
 * the raw identifier in brackets, in the middle of a sentence, and converts without a complaint. The
 * repair is either a reference text on the anchor or link text in the reference.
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
        Collection<String> speaking = new HashSet<>(reading.bibliography());
        speaking.addAll(new SectionAnchors(lines).ids());
        speaking.addAll(
            anchors.all().stream().filter(AnchorMark::labelled).map(AnchorMark::id).collect(Collectors.toSet())
        );
        return new MarkupReferences(lines).all()
            .stream()
            .filter(ReferenceMark::empty)
            .filter(reference -> anchors.ids().contains(reference.target()))
            .filter(reference -> !speaking.contains(reference.target()))
            .map(AnchorReferenceText::finding)
            .toList();
    }

    private static Finding finding(ReferenceMark reference) {
        return new Finding(
            reference.span(),
            "Empty-bracket reference to '%s', whose anchor declares no reference text, "
                .formatted(reference.target())
                + "so the reference renders the raw identifier in brackets",
            Optional.empty()
        );
    }
}
