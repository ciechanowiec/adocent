package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.document.prose.SentenceBoundaries;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.languagetool.Languages;

/**
 * A final period that belongs to an abbreviation rather than closing a sentence.
 *
 * <p>The evidence comes from what adocent already reads as an abbreviation. The embedded sentence
 * rules don't end a sentence after an abbreviation such as {@code Inc.} or {@code art.}. The Polish
 * dictionary reads a word such as {@code itd} as an abbreviation that takes a period. A run of short
 * letter groups each followed by a period, such as {@code n.p.m.} or {@code a.s.l.}, is one too.
 * English {@code etc.} carries none of these marks, so it is named here.
 *
 * @param language the language whose sentence rules and dictionary are read
 */
record ClosingAbbreviation(Language language) {

    private static final Pattern DOTTED = Pattern.compile("(?<![\\p{L}\\p{M}])(?:[\\p{L}\\p{M}]{1,3}\\.){2,}$");

    private static final Pattern LAST_WORD = Pattern.compile("(?<![\\p{L}\\p{M}])([\\p{L}\\p{M}]+)\\.$");

    private static final Pattern NAMED = Pattern.compile("(?i)(?<![\\p{L}\\p{M}])etc\\.$");

    private static final String FOLLOWING = " Abc";

    /**
     * Says whether the period ending the text is the period of an abbreviation.
     *
     * @param text the wording, stripped, whose last character is a period
     * @return whether an abbreviation owns that period
     */
    boolean closes(String text) {
        return DOTTED.matcher(text).find() || NAMED.matcher(text).find() || this.unbroken(text)
            || LAST_WORD.matcher(text).results().findFirst().filter(match -> this.shortened(match.group(1)))
                .isPresent();
    }

    private boolean unbroken(String text) {
        return SentenceBoundaries.in(text + FOLLOWING, this.language()).size() == 1;
    }

    private boolean shortened(String word) {
        try {
            return Languages.getLanguageForShortCode(this.language().label()).getTagger().tag(List.of(word))
                .stream().flatMap(reading -> reading.getReadings().stream())
                .anyMatch(
                    token -> Optional.ofNullable(token.getPOSTag()).filter(tag -> tag.startsWith("brev")).isPresent()
                );
        } catch (IOException exception) {
            throw new FailedRunException("Cannot read the abbreviation", exception);
        }
    }
}
