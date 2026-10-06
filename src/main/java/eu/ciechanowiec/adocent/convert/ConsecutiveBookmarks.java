package eu.ciechanowiec.adocent.convert;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Bookmark range identifiers compacted without changing names, locations or linked text.
 *
 * <p>Word Online can lose a following text run during footnote navigation with the converter's
 * original bookmark identifiers. Compacting retained identifiers works around that interaction while
 * keeping bookmark names and ranges intact. Sparse identifiers themselves are valid DOCX.
 */
record ConsecutiveBookmarks() implements PartTransform {

    private static final XmlRewrite MARKERS = new XmlRewrite(
        "(<w:bookmark(?:Start|End)\\b[^>]*\\bw:id=\")(-?\\d+)(\")"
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
