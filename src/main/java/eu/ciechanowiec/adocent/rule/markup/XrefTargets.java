package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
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

    @Override
    public RuleId id() {
        return MarkupReading.rule("XrefTargets");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ReferenceTargets targets = new ReferenceTargets(parsed);
        return MarkupReferences.of(parsed).all()
            .stream()
            .filter(reference -> targets.resolve(reference.occurrence()).isEmpty())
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
