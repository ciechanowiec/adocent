package eu.ciechanowiec.adocent.rule.wording;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A number or letter typed before the wording of a heading, as in {@code 2.1. Overview}.
 *
 * <p>A label is an arabic number of one to three digits per level, such as {@code 1.}, {@code 2.1.},
 * {@code 2.1} or {@code 1)}, a single Latin letter, such as {@code a)} or {@code A.}, or a Roman
 * numeral, such as {@code IV.}, each also enclosed in brackets, as in {@code (a)}. A paragraph sign with
 * a number, as in {@code § 1. Postanowienia ogólne} or {@code § 2 Zakres umowy}, numbers a section of a
 * contract or terms of service. Without a period it is a label only before a capitalized word, because
 * {@code § 5 umowy} cites a provision. More wording follows the label after whitespace, and bold or
 * italic marks may enclose it. A number or a word that carries no label punctuation
 * stays wording, so
 * {@code 2024 w liczbach}, {@code 5G}, {@code II wojna} and {@code A Guide} open with no label. A
 * single number with a period before a lowercase word is a Polish ordinal, as in {@code 18. urodziny},
 * and a decimal number before a unit or magnitude is a quantity, as in {@code 1.5 GHz}. A component
 * with a leading zero belongs to a date rather than to a section number.
 *
 * @param label  the label as written
 * @param offset the first character of the label within the wording
 * @param end    the first character of the wording after the label and the whitespace behind it
 */
public record HeadingLabel(String label, int offset, int end) {

    private static final String NUMBER = "(?:[1-9]\\p{Nd}{0,2}|0)(?!\\p{Nd})";

    private static final String ROMAN = "(?=[IVXLCDM]+[.)])M{0,3}(?:CM|CD|D?C{0,3})(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3})"
        + "|(?=[ivxlcdm]+[.)])m{0,3}(?:cm|cd|d?c{0,3})(?:xc|xl|l?x{0,3})(?:ix|iv|v?i{0,3})";

    private static final String CORE = "(?:%s(?:\\.%s)*|[A-Za-z]|%s)".formatted(NUMBER, NUMBER, ROMAN);

    private static final String SECTION = "§\\h*" + NUMBER + "[a-z]{0,3}\\.?";

    private static final Pattern LABEL = Pattern.compile(
        "^\\h*[*_]{0,2}(?<label>\\(%s\\)|%s[.)]|%s(?:\\.%s)+|%s)[*_]{0,2}\\h+(?=(?<next>\\S+))"
            .formatted(CORE, CORE, NUMBER, NUMBER, SECTION)
    );

    private static final Pattern ORDINAL = Pattern.compile(NUMBER + "\\.");

    private static final Pattern DECIMAL = Pattern.compile(NUMBER + "(?:\\." + NUMBER + ")+");

    private static final Set<String> UNITS = Set.of(
        "GHz", "MHz", "kHz", "Hz", "GB", "MB", "KB", "TB", "km", "m", "cm", "mm", "kg", "g", "mg", "µg", "l",
        "ml", "%", "mln", "mld", "tys.", "million", "billion", "thousand", "percent", "x", "times", "V", "W", "kW",
        "MW", "s", "ms", "h", "min"
    );

    /**
     * Reads the label that opens the wording of a heading.
     *
     * @param wording the heading content, whose leading whitespace is skipped
     * @return the label, or empty when the heading opens with wording
     */
    public static Optional<HeadingLabel> of(String wording) {
        Matcher found = LABEL.matcher(wording);
        return Optional.of(found)
            .filter(Matcher::find)
            .filter(HeadingLabel::numbering)
            .map(matched -> new HeadingLabel(matched.group("label"), matched.start("label"), matched.start("next")));
    }

    private static boolean numbering(Matcher found) {
        String label = found.group("label");
        String next = found.group("next");
        boolean ordinal = ORDINAL.matcher(label).matches() && Character.isLowerCase(next.codePointAt(0));
        boolean quantity = DECIMAL.matcher(label).matches() && UNITS.contains(next.replaceFirst("[,.;:]$", ""));
        boolean citation = label.startsWith("§") && !label.endsWith(".") && opensLowercase(next);
        return !(ordinal || quantity || citation);
    }

    private static boolean opensLowercase(String word) {
        return word.codePoints().filter(Character::isLetter).findFirst().stream().noneMatch(Character::isUpperCase);
    }
}
