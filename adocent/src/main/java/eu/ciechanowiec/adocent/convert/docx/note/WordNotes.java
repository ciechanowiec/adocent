package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Native Word note placement, applied after the shared note formatting.
 *
 * @param placement where the converted document places its notes
 */
public record WordNotes(FootnotePlacement placement) {

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String ENDNOTES = "word/endnotes.xml";

    private static final String RELATIONSHIPS = "word/_rels/footnotes.xml.rels";

    private static final String DOCUMENT = "word/document.xml";

    private static final String STYLES = "word/styles.xml";

    private static final Pattern ORDINARY_ENDNOTE = Pattern.compile("(?U)<w:endnote\\b(?![^>]*w:type=)[^>]*>");

    /**
     * Sets native placement without flattening the notes into ordinary paragraphs.
     *
     * @param target the converted Word archive
     */
    public void applied(Path target) {
        this.applied(DocxArchive.read(target)).writtenTo(target);
    }

    /**
     * Places the notes of a converted archive where the placement asks, with continuous counters.
     *
     * @param archive the converted archive
     * @return the archive with its notes placed
     */
    public DocxArchive applied(DocxArchive archive) {
        DocxArchive notes = this.placement() == FootnotePlacement.END ? endnotes(archive) : archive;
        DocxArchive placed = notes.with(
            DOCUMENT, new WordNoteProperties(this.placement()).applied(notes.text(DOCUMENT))
        );
        String settings = "word/settings.xml";
        return placed.carries(settings)
            ? placed.with(settings, new WordNoteProperties(this.placement()).settings(placed.text(settings))) : placed;
    }

    private static DocxArchive endnotes(DocxArchive archive) {
        if (!archive.carries(FOOTNOTES)) {
            return archive;
        }
        if (ORDINARY_ENDNOTE.matcher(archive.text(ENDNOTES)).find()) {
            throw new FailedRunException(
                "The DOCX already contains endnotes that cannot be replaced by converted notes"
            );
        }
        Map<String, byte[]> parts = archive.parts();
        parts.remove(FOOTNOTES);
        parts.put(ENDNOTES, renamed(archive.text(FOOTNOTES)).getBytes(StandardCharsets.UTF_8));
        if (archive.carries(RELATIONSHIPS)) {
            parts.put("word/_rels/endnotes.xml.rels", parts.remove(RELATIONSHIPS));
        }
        DocxArchive moved = new DocxArchive(parts);
        return moved.with(DOCUMENT, renamed(moved.text(DOCUMENT)))
            .with(STYLES, new EndnoteStyles().applied(moved.text(STYLES)))
            .with("[Content_Types].xml", metadata(moved.text("[Content_Types].xml")))
            .with("word/_rels/document.xml.rels", metadata(moved.text("word/_rels/document.xml.rels")));
    }

    private static String renamed(String xml) {
        return xml.replaceAll("(?U)(</?w:)footnote(s|Reference|Ref|Pr)?\\b", "$1endnote$2")
            .replaceAll("(w:val=\")Footnote(Text|BlockText|Reference|Anchor)(\")", "$1Endnote$2$3");
    }

    private static String metadata(String xml) {
        return xml.replace("/word/footnotes.xml\"", "/word/endnotes.xml\"")
            .replace("Target=\"footnotes.xml\"", "Target=\"endnotes.xml\"")
            .replace("/relationships/footnotes\"", "/relationships/endnotes\"")
            .replace("wordprocessingml.footnotes+xml\"", "wordprocessingml.endnotes+xml\"");
    }
}
