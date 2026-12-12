package eu.ciechanowiec.adocent.convert.docx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Callouts of code written out as the numbers a reader matches between the code and its notes.
 *
 * <p>The DocBook renderer marks a callout in code as an empty element that names it, and lists the
 * notes in a callout list whose items name the markers they explain. The DOCX writer drops the empty
 * element and lays the list out under bullets, so the code loses its numbers and the notes their
 * order. Each marker is therefore written as its number in parentheses, which is the form the HTML
 * renderer gives a callout when no icon font is in use, and each note is written as paragraphs of
 * its own opening with the same number.
 *
 * <p>The number of a note is its place in its list, and the markers it names carry that number. A
 * marker that no note names has no number to show and is left for the writer to drop, as it was.
 * The identity of a list, which a cross reference may point at, is kept on its first paragraph.
 */
@UtilityClass
final class NumberedCallouts {

    private static final Pattern LISTS = Pattern.compile(
        "(?U)<calloutlist\\b([^>]*)>(.*?)</calloutlist>", Pattern.DOTALL
    );

    private static final Pattern ITEMS = Pattern.compile(
        "(?U)<callout\\s+arearefs=\"([^\"]*)\"\\s*>\\s*<para>", Pattern.DOTALL
    );

    private static final Pattern MARKERS = Pattern.compile("(?U)<co\\s+xml:id=\"([^\"]+)\"\\s*/>");

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final Pattern IDENTITY = Pattern.compile("\\sxml:id=\"([^\"]+)\"");

    private static final Pattern TITLE = Pattern.compile("(?U)\\A\\s*<title>(.*?)</title>", Pattern.DOTALL);

    /**
     * Numbers every callout marker and every callout note of the intermediate.
     *
     * @param docbook the intermediate the DOCX writer is to read
     * @return the intermediate with numbered markers and notes written as numbered paragraphs
     */
    static String applied(String docbook) {
        Map<String, Integer> numbers = new HashMap<>();
        LISTS.matcher(docbook).results().forEach(list -> numbered(list.group(2), numbers));
        String marked = MARKERS.matcher(docbook).replaceAll(
            marker -> Matcher.quoteReplacement(
                Optional.ofNullable(numbers.get(marker.group(1))).map(number -> "(" + number + ")")
                    .orElse(marker.group())
            )
        );
        return LISTS.matcher(marked).replaceAll(list -> Matcher.quoteReplacement(notes(list.group(1), list.group(2))));
    }

    private static void numbered(String list, Map<String, Integer> numbers) {
        List<MatchResult> items = ITEMS.matcher(list).results().toList();
        for (int index = 0; index < items.size(); index++) {
            int number = index + 1;
            SPACES.splitAsStream(items.get(index).group(1).strip()).forEach(marker -> numbers.put(marker, number));
        }
    }

    /*
     * The notes of one list as plain paragraphs, the title first where the list carries one. The
     * identity of the list moves to the first paragraph written, so that a reference to the list
     * still reaches it.
     */
    private static String notes(String attributes, String list) {
        Matcher identity = IDENTITY.matcher(attributes);
        String anchor = identity.find() ? "<anchor xml:id=\"" + identity.group(1) + "\"/>" : "";
        Matcher title = TITLE.matcher(list);
        boolean titled = title.find();
        String body = titled ? "<simpara>" + anchor + title.group(1) + "</simpara>" + list.substring(title.end())
            : list;
        String first = titled ? "" : anchor;
        AtomicInteger number = new AtomicInteger();
        return ITEMS.matcher(body).replaceAll(_ -> Matcher.quoteReplacement(item(number.incrementAndGet(), first)))
            .replace("</callout>", "");
    }

    private static String item(int number, String first) {
        return "<para>" + (number == 1 ? first : "") + "(" + number + ") ";
    }
}
