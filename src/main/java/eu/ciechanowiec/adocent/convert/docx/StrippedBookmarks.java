package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.HashSet;
import java.util.Set;

/**
 * Every anchor of a converted DOCX nothing points at, dropped.
 *
 * <p>An anchor is the mechanism a word processor offers a person for jumping to a place, and one it
 * lists by name. A source that gives an identifier to every heading it writes therefore fills that
 * list with names a reader has no reason to see and no other way to arrive at.
 * The retained range identifiers are compacted after unused anchors are removed.
 *
 * @param referenced the anchors something points at, which are the ones kept
 */
record StrippedBookmarks(ReferencedAnchors referenced) implements PartTransform {

    private static final XmlRewrite OPENINGS = new XmlRewrite(
        "<w:bookmarkStart w:id=\"(\\d+)\" w:name=\"([^\"]*)\"\\s*/>\\s*"
    );

    private static final XmlRewrite CLOSINGS = new XmlRewrite("<w:bookmarkEnd w:id=\"(\\d+)\"\\s*/>\\s*");

    @Override
    public String applied(String xml) {
        Set<String> dropped = new HashSet<>();
        String opened = OPENINGS.in(
            xml,
            anchor -> {
                if (this.referenced().reached(anchor.group(2))) {
                    return anchor.group();
                }
                dropped.add(anchor.group(1));
                return "";
            }
        );
        return new ConsecutiveBookmarks().applied(
            CLOSINGS.in(opened, anchor -> dropped.contains(anchor.group(1)) ? "" : anchor.group())
        );
    }
}
