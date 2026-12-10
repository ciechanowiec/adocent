package eu.ciechanowiec.adocent.convert.docx;

import java.util.ArrayList;
import java.util.List;

/**
 * The runs one piece of running text is written as, with the formatting the text stands inside.
 *
 * <p>Before the inlines of a piece are written, plain characters that meet, and plain characters on
 * both sides of a single space, are joined into one run. A space anywhere else, and any line end, is
 * written as a run of its own. Every inline writes into the same sequence of markup, in order.
 *
 * @param body   the body the paragraph is written into, which numbers notes, links and bookmarks
 * @param look   the formatting the text stands inside
 * @param output the markup written so far
 */
record Runs(Body body, RunLook look, List<String> output) {

    /**
     * Writes one piece of running text standing inside no formatting.
     *
     * @param body    the body the text is written into
     * @param content the text
     * @return the runs of the text
     */
    static String of(Body body, Inlines content) {
        List<String> output = new ArrayList<>();
        new Runs(body, RunLook.plain(), output).written(content);
        return String.join("", output);
    }

    /**
     * Writes running text.
     *
     * @param content the text
     */
    void written(Inlines content) {
        RunText.joined(content.items()).forEach(inline -> inline.written(this));
    }

    /**
     * Gives the runs of text standing inside one more formatting.
     *
     * @param formatting the inner formatting
     * @return the runs of the text inside it
     */
    Runs formatted(Formatting formatting) {
        return new Runs(this.body(), this.look().with(formatting.properties()), this.output());
    }

    /**
     * Gives the runs of text set in a character style.
     *
     * @param style the character style
     * @return the runs of the text in that style
     */
    Runs styled(String style) {
        return new Runs(this.body(), this.look().styled(style), this.output());
    }

    /**
     * Gives the same runs, written into other markup.
     *
     * @param other the markup to write into
     * @return the runs writing there
     */
    Runs into(List<String> other) {
        return new Runs(this.body(), this.look(), other);
    }

    /**
     * Writes one run of text.
     *
     * @param text the text of the run
     */
    void text(String text) {
        this.output().add(
            "<w:r>%s<w:t xml:space=\"preserve\">%s</w:t></w:r>".formatted(this.look().markup(), XmlText.escaped(text))
        );
    }

    /**
     * Writes markup that is not a run of text.
     *
     * @param markup the markup
     */
    void markup(String markup) {
        this.output().add(markup);
    }
}
