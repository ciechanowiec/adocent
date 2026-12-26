package eu.ciechanowiec.adocent.convert.docx.numbering;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Every numbering of a converted DOCX that stands for a continuation rather than a list.
 *
 * <p>Text written under a list item, rather than as an item of its own, reaches the converter as a
 * block attached to that item, and the converter renders it as an item of a list whose marker is one
 * space. Such a paragraph is not an item and must not be laid out as one: it belongs at the text
 * column of the item it continues, with nothing standing back from it.
 *
 * @param numbers the numberings whose first level carries the marker that says nothing
 */
public record ContinuationNumbers(Set<String> numbers) {

    private static final Pattern ABSTRACTS = Pattern.compile(
        "(?U)<w:abstractNum\\b[^>]*w:abstractNumId=\"(\\d+)\"[^>]*>(.*?)</w:abstractNum>", Pattern.DOTALL
    );

    private static final Pattern FIRST = Pattern.compile(
        "<w:lvl w:ilvl=\"0\">(.*?)</w:lvl>", Pattern.DOTALL
    );

    private static final Pattern NUMBERS = Pattern.compile(
        "<w:num w:numId=\"(\\d+)\">(.*?)</w:num>", Pattern.DOTALL
    );

    private static final Pattern ABSTRACT = Pattern.compile("<w:abstractNumId w:val=\"(\\d+)\"\\s*/>");

    private static final String INVISIBLE = "<w:lvlText w:val=\" \" />";

    /**
     * Copies the numberings, so that what is read here cannot be written from elsewhere.
     *
     * @param numbers the numberings that stand for a continuation
     */
    public ContinuationNumbers {
        numbers = Set.copyOf(numbers);
    }

    /**
     * Reads which numberings of one document stand for a continuation.
     *
     * @param numbering the numbering of the document, as it stands after being corrected
     * @return the numberings that stand for a continuation
     */
    public static ContinuationNumbers in(String numbering) {
        Set<String> invisible = ABSTRACTS.matcher(numbering).results()
            .filter(shape -> invisible(shape.group(2)))
            .map(shape -> shape.group(1))
            .collect(Collectors.toUnmodifiableSet());
        return new ContinuationNumbers(
            NUMBERS.matcher(numbering).results()
                .filter(number -> named(number.group(2), invisible))
                .map(number -> number.group(1))
                .collect(Collectors.toUnmodifiableSet())
        );
    }

    private static boolean invisible(String shape) {
        Matcher first = FIRST.matcher(shape);
        return first.find() && first.group(1).contains(INVISIBLE);
    }

    private static boolean named(String number, Set<String> shapes) {
        Matcher shape = ABSTRACT.matcher(number);
        return shape.find() && shapes.contains(shape.group(1));
    }

    /**
     * Tells whether one numbering stands for a continuation.
     *
     * @param number the numbering to ask about
     * @return whether it stands for a continuation
     */
    boolean carries(String number) {
        return this.numbers().contains(number);
    }
}
