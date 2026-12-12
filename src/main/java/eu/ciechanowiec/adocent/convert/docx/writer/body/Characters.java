package eu.ciechanowiec.adocent.convert.docx.writer.body;

/**
 * A stretch of running text that holds no space a reader breaks lines at.
 *
 * <p>What is read from DocBook as one stretch holds no space of its own, but adjacent stretches, and
 * stretches around a single space, are joined into one run when they are written.
 *
 * @param value the characters
 */
public record Characters(String value) implements Inline {

    @Override
    public void written(Runs runs) {
        runs.text(this.value());
    }

    @Override
    public String text() {
        return this.value();
    }

    /**
     * Joins characters that follow these into one piece of text.
     *
     * @param following the characters that follow
     * @return the characters of both, in order
     */
    Characters joined(Characters following) {
        return new Characters(this.value() + following.value());
    }
}
