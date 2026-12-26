package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bookmark range identifiers compacted without changing names, locations or linked text.
 *
 * <p>Identifiers follow the order in which retained markers occur in the document. Sparse identifiers
 * are also valid DOCX, and compacting them does not establish compatibility with a particular editor.
 */
record ConsecutiveBookmarks() implements PartTransform {

    private static final XmlRewrite MARKERS = new XmlRewrite(
        "(?U)(<w:bookmark(?:Start|End)\\b[^>]*\\bw:id=\")(-?\\d+)(\")"
    );

    @Override
    public String applied(String xml) {
        Map<String, String> identifiers = new LinkedHashMap<>();
        return MARKERS.in(
            xml, marker -> marker.group(1)
                + identifiers.computeIfAbsent(marker.group(2), _ -> Integer.toString(identifiers.size()))
                + marker.group(3)
        );
    }
}
