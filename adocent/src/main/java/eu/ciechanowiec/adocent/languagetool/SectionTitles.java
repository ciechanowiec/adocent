package eu.ciechanowiec.adocent.languagetool;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.vocabulary.TermText;
import eu.ciechanowiec.adocent.vocabulary.TermText.ItalicSpan;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Capitalized italic section titles that a Polish sentence names right after the noun
 * {@code sekcja}.
 *
 * <p>In {@code Szczegóły znajdziesz w sekcji _Co musisz przygotować_.} the italic words are the
 * title of the section the sentence points to, not a clause of that sentence, so the verb inside
 * them is no predicate of it. The noun is read in any of its forms, as in {@code w sekcji},
 * {@code sekcję} or {@code w sekcjach}, and it stands directly before the title. Italics after any
 * other word, and italics opening with a small letter, remain ordinary emphasis.
 *
 * @param written the sentence reading with its italic delimiters retained
 */
record SectionTitles(String written) {

    private static final Pattern PRECEDING = Pattern.compile("(?U)\\b(\\p{L}+)\\s+$");

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    private static final String SECTION = "sekcja";

    /**
     * Reads the titles named after the noun {@code sekcja}.
     *
     * @return the recognized titles at their positions within the supplied reading
     */
    List<ItalicSpan> all() {
        TermText text = new TermText(this.written());
        return text.italics().stream()
            .filter(span -> Character.isUpperCase(this.written().codePointAt(span.start())))
            .filter(span -> named(text.unmarked().substring(0, span.start()))).toList();
    }

    private static boolean named(String before) {
        return PRECEDING.matcher(before).results().anyMatch(found -> READINGS.reads(found.group(1), "subst:", SECTION));
    }
}
