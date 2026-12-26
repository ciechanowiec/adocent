package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.regex.Pattern;

/**
 * The wording of an editing declaration in one language.
 *
 * <p>An English declaration reads <em>I'll edit the</em> section <em>section to follow</em> the
 * guideline. A Polish one reads <em>Zredaguję sekcję</em> section <em>zgodnie z</em> the guideline,
 * with the guideline named <em>wytycznymi</em> or, after <em>według</em>, <em>wytycznych</em>. The
 * opening carries the editing verb in the group named {@code verb}, which is where the finding
 * stands.
 *
 * @param opening      the wording before the section reference
 * @param relation     the wording between the two references
 * @param sectionLabel the link text of the section reference
 * @param guideLabel   the link text of the guideline reference
 */
record DeclarationForm(Pattern opening, Pattern relation, Pattern sectionLabel, Pattern guideLabel) {

    private static final DeclarationForm ENGLISH = new DeclarationForm(
        Pattern.compile("\\s*I(?:'ll| will)\\s+(?<verb>edit)\\s+the\\s+"),
        Pattern.compile("\\s+section\\s+to\\s+follow\\s+"),
        Pattern.compile("[A-Za-z]+(?:\\s+[A-Za-z]+)*"),
        Pattern.compile("the\\s+(?:writing\\s+)?guideline")
    );

    private static final DeclarationForm POLISH = new DeclarationForm(
        Pattern.compile("\\s*(?<verb>Zredaguję|Przeredaguję|Poprawię|Edytuję|Dostosuję)\\s+sekcję\\s+"),
        Pattern.compile(",?\\s+(?:zgodnie\\s+z|według|tak,?\\s+aby\\s+była\\s+zgodna\\s+z)\\s+"),
        Pattern.compile("\\p{L}+(?:\\s+\\p{L}+)*"),
        Pattern.compile("(?:wytycznymi|wytycznych)(?:\\s+(?:pisania|redakcyjnymi|redakcyjnych))?")
    );

    /**
     * Gives the wording of a declaration in a language.
     *
     * @param language the language of the document
     * @return the wording of that language
     */
    static DeclarationForm of(Language language) {
        return language == Language.POLISH ? POLISH : ENGLISH;
    }
}
