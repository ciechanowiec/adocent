package eu.ciechanowiec.adocent.convert.docx.writer.numbering;

import java.util.Arrays;
import java.util.Optional;

/**
 * The kinds of numbers a numbered list counts in.
 *
 * <p>A list counts in the kind its source names, and in Arabic numerals when it names none or one
 * that is not among these. Each kind has a digit of its own, which names the numbering definition of
 * the lists that count in it.
 *
 * @see NumberMarker
 */
enum Numeration {

    /**
     * Arabic numerals.
     */
    ARABIC("arabic", "decimal", "4"),

    /**
     * Lowercase Roman numerals.
     */
    LOWER_ROMAN("lowerroman", "lowerRoman", "5"),

    /**
     * Uppercase Roman numerals.
     */
    UPPER_ROMAN("upperroman", "upperRoman", "6"),

    /**
     * Lowercase Latin letters.
     */
    LOWER_ALPHA("loweralpha", "lowerLetter", "7"),

    /**
     * Uppercase Latin letters.
     */
    UPPER_ALPHA("upperalpha", "upperLetter", "8");

    private final String source;

    private final String format;

    private final String digit;

    Numeration(String source, String format, String digit) {
        this.source = source;
        this.format = format;
        this.digit = digit;
    }

    /**
     * Finds the kind of numbers a source names.
     *
     * @param named the numeration the source names, or nothing when it names none
     * @return the kind of numbers
     */
    static Numeration of(Optional<String> named) {
        return named.flatMap(
            name -> Arrays.stream(values()).filter(numeration -> numeration.source.equals(name)).findFirst()
        ).orElse(ARABIC);
    }

    /**
     * Gives the format a numbering level counts in.
     *
     * @return the format
     */
    String format() {
        return this.format;
    }

    /**
     * Gives the digit that names the kind among numbering definitions.
     *
     * @return the digit
     */
    String digit() {
        return this.digit;
    }
}
