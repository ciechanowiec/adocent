package eu.ciechanowiec.adocent.convert.docx;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Every anchor a converted DOCX points at from somewhere in itself.
 *
 * <p>The converter writes an anchor for every block a source gives an identifier to, whether anything
 * points at it or not, and a word processor lists all of them where it offers a person a place to
 * jump to. An anchor is reachable through a link, through a cross-reference, or through a field, and
 * an anchor reached through none of the three is one a reader has no way to arrive at.
 *
 * @param names the anchors something points at
 */
public record ReferencedAnchors(Set<String> names) {

    private static final Pattern LINKED = Pattern.compile("w:anchor=\"([^\"]+)\"");

    private static final Pattern INSTRUCTED = Pattern.compile(
        "<w:instrText[^>]*>([^<]*)</w:instrText>"
    );

    private static final Pattern FIELD = Pattern.compile(
        "(?:PAGEREF|REF|HYPERLINK\\s+\\\\l)\\s+\"?([^\"\\s\\\\]+)"
    );

    /**
     * Copies the anchors, so that what is read here cannot be written from elsewhere.
     *
     * @param names the anchors something points at
     */
    public ReferencedAnchors {
        names = Set.copyOf(names);
    }

    /**
     * Reads every anchor the given pieces of a document point at.
     *
     * @param parts the pieces to read
     * @return the anchors they point at between them
     */
    public static ReferencedAnchors in(List<String> parts) {
        Set<String> found = new HashSet<>();
        for (String part : parts) {
            LINKED.matcher(part).results().map(link -> link.group(1)).forEach(found::add);
            INSTRUCTED.matcher(part).results()
                .flatMap(instruction -> FIELD.matcher(instruction.group(1)).results())
                .map(field -> field.group(1))
                .forEach(found::add);
        }
        return new ReferencedAnchors(found);
    }

    /**
     * Tells whether something points at one anchor.
     *
     * @param name the anchor to ask about
     * @return whether anything points at it
     */
    public boolean reached(String name) {
        return this.names().contains(name);
    }
}
