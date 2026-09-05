package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Rejects a paragraph opening with a demonstrative that stands in for a concept it doesn't name.
 *
 * <p>A concept an earlier paragraph introduced enters a later paragraph by name. A demonstrative
 * shorthand such as this split or that mechanism doesn't reach across the paragraph boundary,
 * because the new paragraph offers no antecedent and the reader guesses among every candidate of the
 * paragraph before it. The guideline asks the first mention of a new paragraph to be the defined term
 * or a noun phrase that identifies the concept, so a paragraph whose first sentence opens with a
 * demonstrative is objected to.
 *
 * <p>A demonstrative followed by a finite verb names nothing at all, and {@link BareDemonstrative}
 * reads that, so this rule leaves it alone and the two never object to one sentence together. A
 * demonstrative naming a part of the document itself is left alone as well: a document, a section or
 * a rule was never introduced in an earlier paragraph, so pointing at one resolves against the
 * document the reader holds rather than against a candidate the paragraph before offered. A sentence
 * written in a table cell or as a fragment on a list-item line is no paragraph opening of its own.
 */
record ParagraphDemonstrative() implements BuiltInCheck {

    private static final Set<String> PARTS = Set.of(
        "document", "specification", "guideline", "runbook", "report", "part", "section", "chapter",
        "register", "rule", "appendix"
    );

    private static final int OPENER = 0;

    private static final int NAMED = 1;

    @Override
    public RuleId id() {
        return ProseReading.rule("ParagraphDemonstrative");
    }

    @Override
    public List<Finding> findings(Document document) {
        return TaggedSentence.of(document).stream()
            .filter(TaggedSentence::standing)
            .filter(TaggedSentence::opening)
            .flatMap(sentence -> shorthand(sentence).stream())
            .toList();
    }

    private static Optional<Finding> shorthand(TaggedSentence sentence) {
        return sentence.at(OPENER)
            .filter(TaggedToken::demonstrative)
            .filter(_ -> !sentence.verbAfterOpener())
            .filter(_ -> !documentPart(sentence))
            .map(opener -> raised(sentence, opener));
    }

    private static Finding raised(TaggedSentence sentence, TaggedToken opener) {
        return sentence.found(
            opener,
            opener,
            ("Paragraph opens with '%s', a demonstrative standing in for a concept an earlier "
                + "paragraph named; open with the name instead").formatted(opener.surface())
        );
    }

    /*
     * The word written directly after the demonstrative settles whether the phrase names a part of
     * the document. Reading past a modifier would let a phrase such as these report figures pass on
     * a word that modifies the head rather than being it.
     */
    private static boolean documentPart(TaggedSentence sentence) {
        return sentence.at(NAMED).filter(named -> named.lemmaAmong(PARTS)).isPresent();
    }
}
