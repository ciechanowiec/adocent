package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * A line break the author asked for inside a paragraph.
 *
 * <p>The break is written as a run of its own that carries no formatting, whatever formatting it
 * stands inside.
 */
public record LineBreak() implements Inline {

    @Override
    public void written(Runs runs) {
        runs.markup("<w:r><w:br /></w:r>");
    }

    @Override
    public String text() {
        return Space.TEXT;
    }
}
