package eu.ciechanowiec.adocent.rule.structure.heading;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.structure.reading.Heading;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureReading;
import eu.ciechanowiec.adocent.rule.wording.HeadingLabel;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a section heading that opens with a typed number or letter.
 *
 * <p>adocent documents number their sections automatically, so a number typed into a section heading
 * is printed beside the generated one, and the two can disagree. The document title and a discrete
 * heading are not numbered, so they are not read. The label is read in the author-written wording,
 * which looks through bold or italic marks around it. Removing the label and the whitespace behind it
 * is offered as the repair when no such mark is written inside that stretch.
 */
record HeadingNumber() implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("HeadingNumber");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        return new StructureReading(parsed).actualHeadings().stream()
            .filter(heading -> heading.level() >= 2)
            .flatMap(heading -> finding(heading, language).stream())
            .toList();
    }

    private static Optional<Finding> finding(Heading heading, Language language) {
        return HeadingLabel.of(heading.wording()).map(
            label -> new Finding(
                heading.line().span(heading.column() + label.offset(), heading.column() + label.end() - 1),
                WordingCatalog.carried().formatted(StructureHeadingMessage.TYPED_LABEL, language, label.label()),
                Optional.of(heading.written().substring(label.offset(), label.end()))
                    .filter(written -> written.strip().equals(label.label()))
                    .map(_ -> "")
            )
        );
    }
}
