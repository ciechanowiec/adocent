package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * A space between words, written on a line of the source.
 *
 * <p>A space is written as a run of one space. It is joined into the characters on both sides of it
 * when both are plain characters, and stands as a run of its own otherwise.
 */
public record Space() implements Inline {

    /**
     * The text a space is written as.
     */
    public static final String TEXT = " ";

    @Override
    public void written(Runs runs) {
        runs.text(TEXT);
    }

    @Override
    public String text() {
        return TEXT;
    }
}
