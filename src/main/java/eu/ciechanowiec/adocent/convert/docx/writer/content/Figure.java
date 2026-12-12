package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import java.util.Optional;

/**
 * A picture standing on its own, with the caption it may carry.
 *
 * <p>A figure without a caption is one paragraph in the figure style holding the picture, which is no
 * paragraph of body text, so the paragraph after it opens a passage. A figure with a caption is a
 * paragraph in the captioned figure style holding the picture, followed by a paragraph in the image
 * caption style holding the caption, which is the paragraph the next one follows.
 *
 * <p>A figure whose picture file does not exist shows the alternative text of the picture in its
 * place, as a compact centred paragraph in the one cell of a figure table, followed by the caption
 * where there is one. The paragraph in the cell is the paragraph the next one follows.
 *
 * @param picture the picture
 * @param caption the caption, or nothing when the figure carries none
 */
public record Figure(Picture picture, Optional<Inlines> caption) implements Block {

    private static final String CENTRED = "<w:jc w:val=\"center\" />";

    @Override
    public void written(Body body) {
        if (this.picture().shown(body.writing())) {
            this.drawn(body);
        } else {
            this.substituted(body);
        }
    }

    @Override
    public String text() {
        return this.caption().map(Inlines::text).orElse("");
    }

    private void drawn(Body body) {
        this.caption().ifPresentOrElse(
            title -> {
                paragraph(body, "CaptionedFigure", Inlines.of(this.picture()));
                paragraph(body, "ImageCaption", title);
                body.writing().paragraphWritten();
            },
            () -> {
                paragraph(body, "Figure", Inlines.of(this.picture()));
                body.writing().passageOpened();
            }
        );
    }

    private void substituted(Body body) {
        ParagraphLook look = body.look().styled(ParagraphStyle.COMPACT).adjusted(CENTRED);
        String cell = "<w:p><w:pPr>" + String.join("", look.properties()) + "</w:pPr>"
            + Runs.of(body, this.picture().alternative()) + "</w:p>";
        body.element(
            """
                <w:tbl><w:tblPr><w:tblStyle w:val="FigureTable" /><w:tblW w:type="auto" w:w="0" />\
                <w:jc w:val="center" /><w:tblLook w:firstRow="0" w:lastRow="0" w:firstColumn="0" w:lastColumn="0" />\
                </w:tblPr><w:tblGrid><w:gridCol w:w="7920" /></w:tblGrid><w:tr><w:tc><w:tcPr />%s</w:tc></w:tr>\
                </w:tbl>""".formatted(cell)
        );
        body.writing().paragraphWritten();
        this.caption().ifPresent(title -> paragraph(body, "ImageCaption", title));
    }

    private static void paragraph(Body body, String style, Inlines content) {
        String properties = String.join("", body.look().styled(style).properties());
        body.element("<w:p><w:pPr>" + properties + "</w:pPr>" + Runs.of(body, content) + "</w:p>");
    }
}
