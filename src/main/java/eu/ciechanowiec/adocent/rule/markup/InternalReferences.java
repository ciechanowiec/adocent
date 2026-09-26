package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Rejects an angle-bracket reference where the reference macro is due.
 *
 * <p>A reference inside a document is written with the reference macro. Its empty-bracket form
 * renders a section title and stays correct when that title changes. A non-section reference supplies
 * reader-facing text in the brackets. The angle-bracket form carries no such text and reads, in the
 * source, as a bare identifier dropped into a sentence.
 *
 * <p>A citation is the exception the bibliography earns: AsciiDoc gives a bibliography anchor its own
 * bracketed identifier as reference text, so the angle-bracket form renders a citation exactly right
 * and is the form a citation is written in.
 */
record InternalReferences() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return MarkupReading.rule("InternalReferences");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        MarkupReading reading = new MarkupReading(parsed);
        Set<String> sources = reading.bibliography();
        return MarkupReferences.of(parsed).all()
            .stream()
            .filter(reference -> !reference.macro())
            .filter(reference -> !sources.contains(reference.target()))
            .map(InternalReferences::finding)
            .toList();
    }

    private static Finding finding(ReferenceMark reference) {
        return new Finding(
            reference.span(),
            "Reference to '%s' written in the angle-bracket form, where a reference inside the "
                .formatted(reference.target())
                + "document is written with the xref macro",
            Optional.empty()
        );
    }
}
