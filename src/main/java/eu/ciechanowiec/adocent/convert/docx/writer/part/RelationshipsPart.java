package eu.ciechanowiec.adocent.convert.docx.writer.part;

import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlText;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The relationships of a converted document: those of the package, of the document and of its notes.
 *
 * <p>The parts every document carries are related to the document under the numbers just above the
 * highest number the reference document takes, the numbering part under the highest of them. The
 * headers and footers of the reference document keep the relationships it gives them. The pictures
 * the document embeds are related to the document after them, and the pictures its notes draw to the
 * notes as well, under the same numbers. Every address linked to is related to the document and to
 * its notes alike, ordered by the address, after the pictures.
 *
 * @param numbered   the highest number the reference document takes
 * @param carried    the relationships of the headers and footers of the reference document
 * @param pictures   the relationships of the pictures the document embeds
 * @param hyperlinks every address linked to, with the number of its relationship
 */
public record RelationshipsPart(
    int numbered, List<String> carried, List<String> pictures, Map<String, Integer> hyperlinks
) {

    private static final List<String> PARTS = List.of(
        "comments:comments.xml", "footnotes:footnotes.xml", "theme:theme/theme1.xml", "fontTable:fontTable.xml",
        "webSettings:webSettings.xml", "settings:settings.xml", "styles:styles.xml", "numbering:numbering.xml"
    );

    /**
     * How many parts every document carries a relationship to, which the numbers of its other
     * relationships start above.
     */
    public static final int CARRIED = PARTS.size();

    private static final String OPENING = "<Relationships xmlns=\"" + WordNamespaces.RELATIONSHIPS + "\"";

    private static final String CLOSING = "</Relationships>";

    /**
     * Copies the relationships so that the part holds what it was given and nothing reaches them after.
     */
    public RelationshipsPart {
        carried = List.copyOf(carried);
        pictures = List.copyOf(pictures);
        hyperlinks = Collections.unmodifiableMap(new LinkedHashMap<>(hyperlinks));
    }

    /**
     * Writes the relationships of the package.
     *
     * @return their markup
     */
    public static String packaged() {
        String types = "http://schemas.openxmlformats.org/";
        return WordNamespaces.DECLARATION + OPENING + ">"
            + "<Relationship Id=\"rId1\" Type=\"%s\" Target=\"word/document.xml\" />"
                .formatted(WordNamespaces.RELATIONSHIP_TYPES + "/officeDocument")
            + "<Relationship Id=\"rId4\" Type=\"%s\" Target=\"docProps/app.xml\" />"
                .formatted(WordNamespaces.RELATIONSHIP_TYPES + "/extended-properties")
            + "<Relationship Id=\"rId3\" Type=\"%s\" Target=\"docProps/core.xml\" />"
                .formatted(types + "package/2006/relationships/metadata/core-properties")
            + "<Relationship Id=\"rId5\" Type=\"%s\" Target=\"docProps/custom.xml\" />"
                .formatted(WordNamespaces.RELATIONSHIP_TYPES + "/custom-properties")
            + CLOSING;
    }

    /**
     * Writes the relationships of the document.
     *
     * @return their markup
     */
    public String document() {
        String parts = IntStream.range(0, CARRIED).map(index -> CARRIED - 1 - index)
            .mapToObj(this::part).collect(Collectors.joining());
        return WordNamespaces.DECLARATION + OPENING + ">" + parts + String.join("", this.carried())
            + String.join("", this.pictures()) + this.links() + CLOSING;
    }

    /**
     * Writes the relationships of the notes.
     *
     * @param drawn the relationships of the pictures the notes draw
     * @return their markup
     */
    public String notes(List<String> drawn) {
        String related = String.join("", drawn) + this.links();
        return WordNamespaces.DECLARATION + OPENING + (related.isEmpty() ? " />" : ">" + related + CLOSING);
    }

    private String part(int index) {
        String[] part = PARTS.get(index).split(":", 2);
        return "<Relationship Type=\"%s/%s\" Id=\"rId%d\" Target=\"%s\" />"
            .formatted(WordNamespaces.RELATIONSHIP_TYPES, part[0], this.numbered() + index + 1, part[1]);
    }

    private String links() {
        return this.hyperlinks().entrySet().stream().map(RelationshipsPart::link).collect(Collectors.joining());
    }

    private static String link(Map.Entry<String, Integer> link) {
        return "<Relationship Type=\"%s/hyperlink\" Id=\"rId%d\" Target=\"%s\" TargetMode=\"External\" />"
            .formatted(WordNamespaces.RELATIONSHIP_TYPES, link.getValue(), XmlText.escaped(link.getKey()));
    }
}
