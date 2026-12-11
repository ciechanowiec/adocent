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
            .map(reference -> finding(reference, parsed.document().language()))
            .toList();
    }

    private static Finding finding(ReferenceMark reference, Language language) {
        return new Finding(
            reference.span(),
            WordingCatalog.carried().formatted(MarkupMessage.UNDECLARED_TARGET, language, reference.target()),
            Optional.empty()
        );
    }
}
