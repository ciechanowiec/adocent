package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * The end of a line of the source in the middle of running text.
 *
 * <p>A reader sees no line end there, so it is written as a space. Unlike a space between words, it
 * is never joined into the characters around it and always stands as a run of its own.
 */
public record SoftBreak() implements Inline {

    @Override
    public void written(Runs runs) {
        runs.text(Space.TEXT);
    }

    @Override
    public String text() {
        return Space.TEXT;
    }
}
