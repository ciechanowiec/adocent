package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * Complete footnotes shared by citation reading and the length-preserving author-wording views.
 *
 * <p>Discovery excludes code and passthrough examples. Bodies retain their original text and cannot
 * continue across a blank paragraph or an excluded source block. Recognized quotation protection is
 * applied only to discovery. It never supplies the captured payload.
 */
@UtilityClass
public final class FootnoteMarkup {

    private static final String PREFIX = "footnote:";

    private static final Pattern OPENING = Pattern.compile(
        "(?U)`+(?:[^`\\n\\x00]|\\n(?!\\h*\\n))++`+|(?<!\\\\)footnote:([\\w-]*)\\["
    );

    private static final Pattern BREAK = Pattern.compile("\\n\\h*\\n");

    /**
     * Reads complete footnotes with the document's expanded exclusion positions.
     *
     * @param source   the expanded source retaining original lines
     * @param excluded the expanded line numbers excluded from author markup
     * @return the complete occurrences in encounter order
     */
    public static List<FootnoteOccurrence> in(DocumentSource source, Set<Integer> excluded) {
        String detected = IntStream.rangeClosed(1, source.count())
            .mapToObj(number -> detectable(source.at(number).text(), excluded.contains(number)))
            .collect(Collectors.joining("\n"));
        return scanned(source.text(), AnchorDeclarations.withoutPassthrough(detected));
    }

    /**
     * Reads complete footnotes inside one already bounded prose fragment.
     *
     * @param written the fragment as originally written
     * @return its complete footnote occurrences
     */
    public static List<FootnoteOccurrence> in(CharSequence written) {
        String source = written.toString();
        return scanned(source, AnchorDeclarations.withoutPassthrough(source));
    }

    /**
     * Blanks complete footnotes in expanded source without moving any original position.
     *
     * @param source   the expanded document
     * @param excluded the excluded expanded source lines
     * @return the masked text with all original line breaks
     */
    public static String blanked(DocumentSource source, Set<Integer> excluded) {
        return blanked(source.text(), in(source, excluded));
    }

    /**
     * Blanks complete footnotes inside a bounded prose fragment.
     *
     * @param written the original fragment
     * @return the same-length text retaining line breaks
     */
    public static String blanked(CharSequence written) {
        return blanked(written.toString(), in(written));
    }

    private static String blanked(String source, List<FootnoteOccurrence> occurrences) {
        StringBuilder masked = new StringBuilder(source);
        occurrences.forEach(
            match -> masked.replace(
                match.start(), match.end(), source.substring(match.start(), match.end()).replaceAll("[^\n]", " ")
            )
        );
        return masked.toString();
    }

    /**
     * Moves a tokenizer boundary through the footnotes it touches.
     *
     * @param written  the original prose fragment
     * @param boundary the exclusive tokenizer boundary
     * @return the exclusive boundary after the attached footnotes
     */
    public static int attachedEnd(CharSequence written, int boundary) {
        int adjusted = boundary;
        for (FootnoteOccurrence match : in(written)) {
            if (match.start() <= adjusted && match.end() >= adjusted) {
                adjusted = match.end();
            }
        }
        return adjusted;
    }

    private static List<FootnoteOccurrence> scanned(String raw, CharSequence detected) {
        List<FootnoteOccurrence> found = new ArrayList<>();
        Matcher opening = OPENING.matcher(detected);
        while (opening.find()) {
            if (opening.group().startsWith(PREFIX)) {
                OptionalInt closing = closing(raw, detected, opening.end());
                closing.ifPresent(
                    close -> found.add(
                        new FootnoteOccurrence(opening.start(), opening.end(), close + 1, opening.group(1))
                    )
                );
                opening.region(closing.orElse(opening.end() - 1) + 1, detected.length());
            }
        }
        return List.copyOf(found);
    }

    private static OptionalInt closing(String raw, CharSequence detected, int bodyStart) {
        return new MacroBody(raw, bodyStart).end().stream()
            .filter(close -> !BREAK.matcher(raw.substring(bodyStart, close)).find())
            .filter(close -> detected.subSequence(bodyStart, close).toString().indexOf(0) < 0)
            .findFirst();
    }

    private static String detectable(String text, boolean excluded) {
        return excluded ? "\0".repeat(text.length()) : text;
    }
}
