package eu.ciechanowiec.adocent.convert.docx;

import eu.ciechanowiec.adocent.convert.docx.box.BoxBoundary;
import eu.ciechanowiec.adocent.convert.docx.code.CodeStyles;
import eu.ciechanowiec.adocent.convert.docx.note.ConsecutiveNotes;
import eu.ciechanowiec.adocent.convert.docx.numbering.ContinuationNumbers;
import eu.ciechanowiec.adocent.convert.docx.numbering.FixedKoreanLabels;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingCorrections;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingPart;
import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * A converted DOCX, corrected into the document this project publishes.
 *
 * <p>What a converter produces is a faithful DOCX and not the document this project describes, and
 * the distance between the two is a long list of small corrections. They are applied to the parts of
 * the archive as text, because what has to be preserved is everything a correction does not touch,
 * byte for byte, and a document rewritten through a model of itself preserves only what the model
 * knows about.
 *
 * <p>The numbering is corrected first and then read back, because three of the corrections to the
 * body measure a paragraph against the numbering it belongs to and must measure it against the
 * numbering that will ship rather than the one that arrived. The table of contents is written before
 * the anchors are gathered, so that the anchors its entries point at are kept. The anchors are
 * gathered before anything that carries one is corrected. A part the document has no need of is simply absent, and a
 * correction to an absent part is not an error.
 *
 * @param target the archive to correct in place
 * @param boxes  the boundaries of the boxed blocks, retained through the DOCX writer
 * @param breaks the page breaks and thematic breaks, retained through the DOCX writer
 */
record DocxFormatting(Path target, List<BoxBoundary> boxes, MarkedBreaks breaks) {

    private static final String STYLES = "word/styles.xml";

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String ENDNOTES = "word/endnotes.xml";

    private static final String DOCUMENT = "word/document.xml";

    DocxFormatting {
        boxes = List.copyOf(boxes);
    }

    DocxFormatting(Path target) {
        this(target, List.of(), MarkedBreaks.of(""));
    }

    /**
     * Corrects the archive where it stands.
     */
    void applied() {
        DocxArchive original = DocxArchive.read(this.target());
        DocxArchive unified = corrected(
            original, NumberingPart.name(), NumberingCorrections.all(original)
        );
        DocxArchive labelled = FixedKoreanLabels.applied(unified);
        DocxArchive numbered = corrected(
            labelled, DOCUMENT, List.of(new FilledContents(labelled.text(STYLES)))
        );
        String numbering = numbered.text(NumberingPart.name());
        List<PartTransform> body = new DocumentCorrections(this.boxes(), this.breaks()).all(
            NumberingLevels.in(numbering),
            ContinuationNumbers.in(numbering),
            ReferencedAnchors.in(referencing(numbered)),
            new CodeStyles(numbered.text(STYLES))
        );
        DocxArchive footnoted = corrected(
            corrected(numbered, STYLES, StyleCorrections.all()), FOOTNOTES, FootnoteCorrections.all()
        );
        ConsecutiveNotes.applied(corrected(footnoted, DOCUMENT, body)).writtenTo(this.target());
    }

    private static DocxArchive corrected(
        DocxArchive archive, String part, List<PartTransform> corrections
    ) {
        if (!archive.carries(part)) {
            return archive;
        }
        String xml = archive.text(part);
        for (PartTransform correction : corrections) {
            xml = correction.applied(xml);
        }
        return archive.with(part, xml);
    }

    /*
     * The parts of the archive that can point at an anchor, which are the ones a person reads.
     */
    private static List<String> referencing(DocxArchive archive) {
        List<String> parts = new ArrayList<>(3);
        for (String part : List.of(DOCUMENT, FOOTNOTES, ENDNOTES)) {
            if (archive.carries(part)) {
                parts.add(archive.text(part));
            }
        }
        return parts;
    }
}
