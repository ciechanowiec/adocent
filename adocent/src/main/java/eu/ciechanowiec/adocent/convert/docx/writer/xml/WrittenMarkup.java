package eu.ciechanowiec.adocent.convert.docx.writer.xml;

import java.util.ArrayList;
import java.util.List;

/**
 * The markup written into one place so far, one piece after another.
 *
 * <p>Every body and every sequence of runs that writes into the same place appends to the same
 * written markup, so the pieces stand in the order they were written, whichever of them wrote them.
 */
public final class WrittenMarkup {

    private final List<String> pieces;

    /**
     * Starts a place that holds no markup yet.
     */
    public WrittenMarkup() {
        this.pieces = new ArrayList<>();
    }

    /**
     * Writes one more piece after the ones written so far.
     *
     * @param markup the piece
     */
    public void add(String markup) {
        this.pieces.add(markup);
    }

    /**
     * Gives the pieces written so far.
     *
     * @return the pieces, in the order they were written
     */
    public List<String> pieces() {
        return List.copyOf(this.pieces);
    }

    /**
     * Gives the markup written so far as one piece.
     *
     * @return the pieces, joined in the order they were written
     */
    public String joined() {
        return String.join("", this.pieces);
    }
}
