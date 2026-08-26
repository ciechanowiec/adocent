package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a cross-reference to an anchor the document declares nowhere.
 *
 * <p>Asciidoctor does not check that a same-document reference resolves: a reference to a deleted or
 * retitled anchor converts without a complaint and leaves a link that goes nowhere. A reference to a
 * generated identifier is left alone here, because that is a different defect with a rule of its own,
 * and one defect is reported once.
 */
record XrefTargets() implements BuiltInCheck {

    private static final String GENERATED = "_";

    @Override
    public RuleId id() {
        return MarkupReading.rule("XrefTargets");
    }

    @Override
    public List<Finding> findings(Document document) {
        MarkupReading reading = new MarkupReading(document);
        List<MarkupLine> lines = reading.lines();
        Collection<String> declared = new HashSet<>(new MarkupAnchors(lines).ids());
        declared.addAll(reading.bibliography());
        return new MarkupReferences(lines).all()
            .stream()
            .filter(reference -> !reference.target().startsWith(GENERATED))
            .filter(reference -> !declared.contains(reference.target()))
            .map(XrefTargets::finding)
            .toList();
    }

    private static Finding finding(ReferenceMark reference) {
        return new Finding(
            reference.span(),
            "Cross-reference targets the anchor '%s', which the document declares nowhere"
                .formatted(reference.target()),
            Optional.empty()
        );
    }
}
