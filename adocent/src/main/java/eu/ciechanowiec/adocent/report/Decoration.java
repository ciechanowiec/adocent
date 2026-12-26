package eu.ciechanowiec.adocent.report;

/**
 * How a report is written on one stream.
 *
 * <p>Color and symbol are one decision rather than two. Both are there for a person reading a
 * terminal, and both are absent from a stream that was redirected somewhere, so a report captured into
 * a file holds the words it would have shown and nothing a reader has to strip.
 *
 * @param applied whether the stream accepts color and symbols
 */
public record Decoration(boolean applied) {

    private static final String RESET = "\033[0m";

    private static final String RED = "\033[31m";

    private static final String YELLOW = "\033[33m";

    private static final String GREEN = "\033[32m";

    private static final String CYAN = "\033[36m";

    private static final String BLUE = "\033[34m";

    private static final String BOLD = "\033[1m";

    private static final String FAINT = "\033[2m";

    private static final String SUCCEEDED = "✔";

    private static final String FAILED = "✖";

    private static final String WARNED = "⚠";

    private static final String NOTHING = "";

    /**
     * Writes the text of something that went wrong.
     *
     * @param text the text to write
     * @return the text, in red where the stream accepts it
     */
    public String red(String text) {
        return this.styled(RED, text);
    }

    /**
     * Writes the text of something worth reporting that is not a defect.
     *
     * @param text the text to write
     * @return the text, in yellow where the stream accepts it
     */
    public String yellow(String text) {
        return this.styled(YELLOW, text);
    }

    /**
     * Writes the text of something that went as it should.
     *
     * @param text the text to write
     * @return the text, in green where the stream accepts it
     */
    public String green(String text) {
        return this.styled(GREEN, text);
    }

    /**
     * Writes the text of a name a reader looks things up by.
     *
     * @param text the text to write
     * @return the text, in cyan where the stream accepts it
     */
    public String cyan(String text) {
        return this.styled(CYAN, text);
    }

    /**
     * Writes the text of a place that holds other things, such as a directory.
     *
     * @param text the text to write
     * @return the text, in blue where the stream accepts it
     */
    public String blue(String text) {
        return this.styled(BLUE, text);
    }

    /**
     * Writes the text a reader's eye should land on first.
     *
     * @param text the text to write
     * @return the text, in bold where the stream accepts it
     */
    public String bold(String text) {
        return this.styled(BOLD, text);
    }

    /**
     * Writes the text a reader needs only after having read the rest.
     *
     * @param text the text to write
     * @return the text, faint where the stream accepts it
     */
    public String faint(String text) {
        return this.styled(FAINT, text);
    }

    /**
     * Gives the mark of a thing that went as it should.
     *
     * @return the mark, or nothing where the stream accepts no symbol
     */
    public String succeeded() {
        return this.marked(SUCCEEDED);
    }

    /**
     * Gives the mark of a thing that went wrong.
     *
     * @return the mark, or nothing where the stream accepts no symbol
     */
    public String failed() {
        return this.marked(FAILED);
    }

    /**
     * Gives the mark of a thing worth reporting that is not a defect.
     *
     * @return the mark, or nothing where the stream accepts no symbol
     */
    public String warned() {
        return this.marked(WARNED);
    }

    /*
     * A mark carries the space that separates it from what it marks, so a stream taking no symbol
     * leaves no space where the symbol would have been and the line starts at its first word.
     */
    private String marked(String symbol) {
        return this.applied() ? symbol + " " : NOTHING;
    }

    private String styled(String style, String text) {
        return this.applied() ? style + text + RESET : text;
    }
}
