package eu.ciechanowiec.adocent.rule.markup.anchor;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.regex.Pattern;

/**
 * The words one document language uses to name a section or appendix beside its title.
 *
 * <p>English places an uninflected word on either side of the title. Polish places an inflected
 * word before the title only, so every case form of that word qualifies and nothing after the title
 * does.
 *
 * @param singular   the alternatives that qualify one title
 * @param plural     the alternatives that one qualifier shared by a group of titles uses
 * @param section    the alternatives fit for a section target
 * @param appendix   the alternatives fit for an appendix target
 * @param identified the start of a title that already identifies its target
 * @param trailing   whether a qualifier may follow the title
 * @param separator  what joins the titles of one group
 */
record QualifierWords(
    String singular, String plural, String section, String appendix, Pattern identified, boolean trailing,
    Pattern separator
) {

    private static final String IDENTIFIER = "(?:[0-9]+(?:\\.[0-9]+)*|[a-z]|[ivxlcdm]+)";

    private static final QualifierWords ENGLISH = new QualifierWords(
        "section|chapter|appendix", "sections|chapters|appendices",
        "section|sections", "appendix|appendices",
        Pattern.compile(
            "(?iU)^(?:(?:section|chapter)\\s+" + IDENTIFIER + "\\b|appendix(?:\\s+"
                + IDENTIFIER + "\\b|\\s*[:.-]|$))"
        ),
        true, Pattern.compile("(?i)\\s*(?:,\\s*(?:(?:and|or)\\s+)?|(?:and|or)\\s+)")
    );

    private static final String POLISH_FORMS = "sekcj\\p{L}*|rozdzia\\p{L}*|załącznik\\p{L}*";

    private static final QualifierWords POLISH = new QualifierWords(
        POLISH_FORMS, POLISH_FORMS, "sekcj\\p{L}*", "załącznik\\p{L}*",
        Pattern.compile(
            "(?iU)^(?:(?:sekcja|rozdział)\\s+" + IDENTIFIER + "\\b|załącznik(?:\\s+"
                + IDENTIFIER + "\\b|\\s*[:.-]|$))"
        ),
        false, Pattern.compile("(?i)\\s*(?:,\\s*(?:(?:i|oraz|lub|albo)\\s+)?|(?:i|oraz|lub|albo)\\s+)")
    );

    static QualifierWords of(Language language) {
        return language == Language.POLISH ? POLISH : ENGLISH;
    }
}
