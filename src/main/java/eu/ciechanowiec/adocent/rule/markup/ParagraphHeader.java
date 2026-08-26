package eu.ciechanowiec.adocent.rule.markup;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One line read as a paragraph header.
 *
 * <p>A paragraph header is the one place the guideline lets bold into body text, so telling a header
 * apart from a bold phrase inside a sentence is what decides whether bold is a defect at all. A
 * header is a bold phrase standing as a whole list item, behind nothing but a list marker and an
 * anchor, and the guideline holds it to sentence case and to no closing period.
 *
 * @param line the line to read as a header
 */
record ParagraphHeader(MarkupLine line) {

    private static final Pattern HEADER = Pattern.compile(
        "^(?:[.*]+\\s+)?(?:\\[\\[[^]]*]]|\\[#[^]]*])?\\s*\\*{1,2}([^*]+)\\*{1,2}\\s*$"
    );

    private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z'-]*");

    /*
     * A minor word stays lowercase in title case too, so it establishes nothing about which case the
     * header is written in.
     */
    private static final Set<String> MINOR = Set.of(
        "a", "an", "and", "as", "at", "but", "by", "for", "from", "in", "into", "nor", "of", "on",
        "or", "per", "the", "to", "via", "with", "without"
    );

    private static final String PERIOD = ".";

    private static final int TITLE_WORDS = 2;

    /**
     * Reads the line as a paragraph header.
     *
     * @return the header text, or nothing when the line is not a paragraph header
     */
    Optional<String> text() {
        return HEADER.matcher(this.line().token())
            .results()
            .findFirst()
            .map(match -> match.group(1).stripTrailing());
    }

    /**
     * Says whether the header closes with a period.
     *
     * @return whether the header text ends in a period
     */
    boolean ended() {
        return this.text().filter(header -> header.endsWith(PERIOD)).isPresent();
    }

    /**
     * Says whether the header is written in title case.
     *
     * <p>An acronym, an identifier and a word with a capital inside it are capitalized whatever the
     * case of the header, so none of them establishes the case. What is left are the ordinary words:
     * two or more of them capitalized, and none of them lowercase, is title case.
     *
     * @return whether the ordinary words of the header follow title capitalization
     */
    boolean titleCased() {
        List<String> ordinary = this.text()
            .stream()
            .map(MarkupLine::codeMasked)
            .flatMap(header -> WORD.matcher(header).results())
            .map(MatchResult::group)
            .filter(word -> !MINOR.contains(word.toLowerCase(Locale.ROOT)))
            .filter(ParagraphHeader::ordinary)
            .toList();
        return ordinary.stream().filter(word -> Character.isUpperCase(word.charAt(0))).count() >= TITLE_WORDS
            && ordinary.stream().noneMatch(word -> Character.isLowerCase(word.charAt(0)));
    }

    /**
     * Gives the one-based column the period closing the header stands at.
     *
     * <p>The period is the last character of the header text, which the closing bold delimiter
     * follows, so the column is counted from where the text starts rather than from where the line
     * ends.
     *
     * @return that column
     */
    int periodColumn() {
        return this.textColumn() + this.text().map(String::length).orElse(1) - 1;
    }

    /**
     * Gives the one-based column the header text starts at.
     *
     * @return that column
     */
    int textColumn() {
        return this.text().map(header -> this.line().text().indexOf(header) + 1).orElse(1);
    }

    private static boolean ordinary(String word) {
        return !word.equals(word.toUpperCase(Locale.ROOT))
            && word.chars().skip(1).noneMatch(Character::isUpperCase);
    }
}
