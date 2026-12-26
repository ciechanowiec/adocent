package eu.ciechanowiec.adocent.notation;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * An act whose established name replaces an introduced abbreviation in every reference.
 *
 * @param name               the established name in its nominative form
 * @param title              the act's full title
 * @param introduced         whether the name is introduced in parentheses after the act's full title
 * @param letters            the capitals whose every other spelling is a rejected variant of the name
 * @param identifier         the number that identifies the act within its full title, when introduced
 * @param rejectedQualifiers the words that a rejected variant writes after the name
 */
public record EstablishedAct(
    String name, String title, boolean introduced, String letters, Optional<String> identifier,
    List<String> rejectedQualifiers
) {

    /**
     * Preserves the catalog as an immutable value.
     */
    public EstablishedAct {
        rejectedQualifiers = List.copyOf(rejectedQualifiers);
    }

    /**
     * Finds the established act whose letters an abbreviation spells.
     *
     * @param written the author's abbreviation
     * @return the act, when the abbreviation is its name or a variant of it
     */
    public static Optional<EstablishedAct> spelling(String written) {
        return PolishLegalNotation.establishedActs().stream().filter(act -> act.spelledBy(written)).findFirst();
    }

    /**
     * Tells whether an abbreviation spells the act's letters, in any case and with or without periods.
     *
     * @param written the author's abbreviation
     * @return whether the abbreviation stands for this act
     */
    public boolean spelledBy(String written) {
        String spelled = written.codePoints().filter(Character::isLetter).mapToObj(Character::toString)
            .collect(Collectors.joining()).toUpperCase(Locale.ROOT);
        return written.matches("(?U)[\\p{L}.]+") && this.letters().equals(spelled);
    }

    /**
     * Tells whether a full title carries the act's identifier as a separate number.
     *
     * @param written the author's full title
     * @return whether the title identifies this act
     */
    public boolean identifiedBy(String written) {
        return this.identifier().filter(
            number -> Pattern.compile("(?<![\\p{L}\\p{N}/])" + Pattern.quote(number) + "(?![\\p{N}/])")
                .matcher(written).find()
        ).isPresent();
    }
}
