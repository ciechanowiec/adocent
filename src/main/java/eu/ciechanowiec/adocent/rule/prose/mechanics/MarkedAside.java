package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * An aside in parentheses that opens with a word marking an example, a restatement or another name.
 *
 * <p>The marker directly after the opening parenthesis says that the parentheses hold supplemental
 * wording, such as examples after "e.g." or another name after "also called", rather than a unit
 * conversion, a range, an acronym, a plural ending or a notation. The opening parenthesis follows
 * no letter or digit, so a function application is not read as an aside. The aside extends to the
 * closing parenthesis that matches the opening one, including any parentheses nested inside it, and
 * an aside the sentence never closes is left to the check for unpaired brackets. A Polish "w tym"
 * followed by a word the dictionary reads in the singular locative means "in this" rather than
 * "including", as in "w tym przypadku", and opens no aside.
 *
 * @param text     the sentence to read
 * @param language the language that decides the markers
 */
record MarkedAside(String text, Language language) {

    private static final Pattern ENGLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}])\\((?:e\\.g\\.|i\\.e\\.|for example\\b|for instance\\b|such as\\b|also called\\b"
            + "|also known as\\b|or\\s|called\\s|including\\s)",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern POLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}])\\((?:np\\.|tj\\.|czyli\\b|m\\.in\\.|tzw\\.|zwany\\b|inaczej\\b|lub\\s"
            + "|na przykład\\b|w tym\\s+(?<following>\\p{L}+))",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CHARACTER_CLASS
    );

    private static final Pattern LOCATIVE = Pattern.compile("(?U)(?:subst|adj):sg:(?:\\p{L}+\\.)*loc\\b.*");

    private static final WordReadings READINGS = new WordReadings(Language.POLISH);

    /**
     * Finds the marked asides of the sentence.
     *
     * @return the offsets of each aside, with its parentheses, in source order
     */
    List<Aside> information() {
        Pattern marker = this.language() == Language.POLISH ? POLISH : ENGLISH;
        return marker.matcher(this.text()).results().filter(this::including).map(MatchResult::start)
            .map(this::closed).flatMap(Optional::stream).toList();
    }

    private boolean including(MatchResult marker) {
        return this.language() != Language.POLISH || Optional.ofNullable(marker.group("following")).filter(
            word -> READINGS.of(word).stream().map(reading -> Optional.ofNullable(reading.getPOSTag()).orElse(""))
                .anyMatch(tag -> LOCATIVE.matcher(tag).matches())
        ).isEmpty();
    }

    private Optional<Aside> closed(int start) {
        return this.closing(start).stream().mapToObj(end -> new Aside(start, end)).findFirst();
    }

    private OptionalInt closing(int start) {
        int depth = 0;
        for (int index = start; index < this.text().length(); index++) {
            depth += nesting(this.text().charAt(index));
            if (depth == 0) {
                return OptionalInt.of(index + 1);
            }
        }
        return OptionalInt.empty();
    }

    private static int nesting(char read) {
        return switch (read) {
            case '(' -> 1;
            case ')' -> -1;
            default -> 0;
        };
    }
}
