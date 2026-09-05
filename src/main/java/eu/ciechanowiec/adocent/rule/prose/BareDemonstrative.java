package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;

/**
 * Rejects a sentence opening with a demonstrative that names no noun.
 *
 * <p>A sentence that opens with a bare this or that points at everything the sentence before it
 * said, and the reader guesses which part is meant. The guideline asks that the demonstrative be
 * followed by the noun it refers to, as in this change or that release, so a demonstrative followed
 * by a verb, with at most adverbs between them, is objected to. A word the engine reads as a noun as
 * well as a verb is taken as the noun, because a sentence such as one about this process running
 * nightly names its noun and a false objection costs more than a missed one. A sentence written
 * directly on a list-item line or in a table cell is a fragment and is left alone.
 */
record BareDemonstrative() implements BuiltInCheck {

    private static final int OPENER = 0;

    @Override
    public RuleId id() {
        return ProseReading.rule("BareDemonstrative");
    }

    @Override
    public List<Finding> findings(Document document) {
        return TaggedSentence.of(document).stream()
            .filter(TaggedSentence::standing)
            .flatMap(sentence -> bare(sentence).stream())
            .toList();
    }

    private static Optional<Finding> bare(TaggedSentence sentence) {
        return sentence.at(OPENER)
            .filter(TaggedToken::demonstrative)
            .filter(_ -> sentence.verbAfterOpener())
            .map(
                opener -> sentence.found(
                    ("Sentence opens with a bare '%s'; name the noun it refers to, as in this change "
                        + "or that release").formatted(opener.surface())
                )
            );
    }
}
