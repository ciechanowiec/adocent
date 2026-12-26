package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.AnonymizedNames;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.prose.corpus.TokenSweep;
import eu.ciechanowiec.adocent.rule.prose.reading.ProseReading;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Rejects a word repeated immediately.
 *
 * <p>An immediate repetition is almost always a typing slip that survived a review, and a reader who
 * meets one stops to decide whether it was deliberate. Either way the second copy carries nothing.
 *
 * <p>A one-letter word before an initial of the same letter, as in {@code w W.}, repeats nothing, because
 * the initial stands for an anonymized name, as {@link AnonymizedNames} describes.
 */
public record Repetition() implements BuiltInCheck {

    private static final String TWICE
        = "(?iuU)\\b(\\p{L}+)\\s+\\1\\b";

    /*
     * Only a repetition the author wrote unbroken is a repetition. Markup between the two words is
     * blanked to spaces that read as the space between two words, so a line saying that a character
     * is `#` is a comment would otherwise be read as saying "is" twice in a row.
     */
    private static final Bilingual<TokenSweep> SWEEP = Bilingual.of(
        language -> new TokenSweep(
            Pattern.compile(TWICE),
            WordingCatalog.carried().text(ProseSentenceMessage.REPEATED_WORD, language),
            (line, match) -> line.unbroken(match) && !initial(line.unmarked(), match.end())
        )
    );

    /*
     * A preposition before an initial, as in "w W.", is no repeated word: the capital and its period
     * stand for an anonymized name.
     */
    private static boolean initial(String text, int end) {
        return new AnonymizedNames(text).initials().stream().anyMatch(run -> run.start() == end - 1);
    }

    @Override
    public RuleId id() {
        return ProseReading.rule("Repetition");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        return SWEEP.in(parsed).found(parsed);
    }
}
