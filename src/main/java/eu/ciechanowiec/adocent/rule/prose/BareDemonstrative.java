package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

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

    private static final Set<String> DEMONSTRATIVES = Set.of("this", "that", "these", "those");

    private static final List<String> DETERMINER = List.of("DT", "WDT");

    private static final List<String> FINITE = List.of("VBZ", "VBP", "VBD", "MD");

    private static final String ADVERB = "RB";

    private static final String NOUN = "NN";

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
            .filter(BareDemonstrative::demonstrative)
            .filter(_ -> verbAfter(sentence))
            .map(
                opener -> sentence.found(
                    ("Sentence opens with a bare '%s'; name the noun it refers to, as in this change "
                        + "or that release").formatted(opener.surface())
                )
            );
    }

    private static boolean demonstrative(TaggedToken token) {
        return DEMONSTRATIVES.contains(token.surface().toLowerCase(Locale.ROOT))
            && DETERMINER.stream().anyMatch(token::tagged);
    }

    private static boolean verbAfter(TaggedSentence sentence) {
        int next = IntStream.range(OPENER + 1, sentence.tokens().size())
            .filter(index -> !sentence.tokens().get(index).tagged(ADVERB))
            .findFirst()
            .orElse(sentence.tokens().size());
        return sentence.at(next)
            .filter(token -> !token.tagged(NOUN))
            .filter(token -> FINITE.stream().anyMatch(token::tagged))
            .isPresent();
    }
}
