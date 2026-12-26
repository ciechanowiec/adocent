package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inline;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Writing;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.Medium;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureExtent;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.StatedSize;
import java.util.Optional;

/**
 * A picture standing in running text, drawn inline as a run of its own.
 *
 * <p>The picture is embedded the first time the document shows it, which numbers its relationship,
 * and the frame of the drawing and the picture inside it are numbered after that, in that order. The
 * run carries no formatting, whatever formatting the picture stands inside. The frame is described by
 * the alternative text, as plain text, and the picture by the name the document points at it with. A
 * picture whose file does not exist is shown as its alternative text, kept apart from the text around
 * it, and numbers nothing. As text, the picture is its alternative text.
 *
 * @param name        the name the document points at the picture with
 * @param alternative the alternative text of the picture
 * @param stated      the width and the height the document states for the picture
 */
public record Picture(String name, Inlines alternative, StatedSize stated) implements Inline {

    @Override
    public void written(Runs runs) {
        Writing writing = runs.body().writing();
        writing.pictures().embedded(this.name(), writing::identity).ifPresentOrElse(
            medium -> this.drawn(runs, medium), () -> new Group(Optional.empty(), this.alternative()).written(runs)
        );
    }

    @Override
    public String text() {
        return this.alternative().text();
    }

    /**
     * Tells whether the file of the picture exists, embedding the picture where it does.
     *
     * @param writing the writing of the document showing the picture
     * @return whether the picture is shown as itself rather than as its alternative text
     */
    boolean shown(Writing writing) {
        return writing.pictures().embedded(this.name(), writing::identity).isPresent();
    }

    private void drawn(Runs runs, Medium medium) {
        Writing writing = runs.body().writing();
        PictureExtent extent = medium.extent(this.stated(), writing.pictures().width());
        int frame = writing.identity();
        int shape = writing.identity();
        runs.markup(new Drawing(medium, extent, frame, shape).markup(this.text(), this.name()));
    }
}
