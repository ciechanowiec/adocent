package eu.ciechanowiec.adocent.document.engine;

/**
 * A block that frames the blocks it holds: an example, an admonition, a sidebar, a quote or an open
 * block. Its frame narrows the text inside it by its inset and takes its padding above the first
 * block it holds and again below the last one.
 *
 * @param delimiter the line that opens the block and closes it again
 *
 * @param inset     how much narrower the text inside is than the text outside, in points
 *
 * @param padding   the room the frame takes above its content and again below it, in points
 *
 * @param kept      whether the converter keeps the block on one page when it fits on one
 */
record Frame(String delimiter, double inset, double padding, boolean kept) {

    private static final double EXAMPLE_INSET = 24;

    private static final double EXAMPLE_PADDING = 14;

    private static final double SIDEBAR_INSET = 30;

    private static final double SIDEBAR_PADDING = 14;

    private static final double QUOTE_INSET = 30;

    private static final double QUOTE_PADDING = 6;

    private static final double ADMONITION_INSET = 77.8;

    private static final double ADMONITION_PADDING = 4;

    static Frame of(String delimiter) {
        return switch (delimiter.charAt(0)) {
            case '=' -> new Frame(delimiter, EXAMPLE_INSET, EXAMPLE_PADDING, true);
            case '*' -> new Frame(delimiter, SIDEBAR_INSET, SIDEBAR_PADDING, true);
            case '_' -> new Frame(delimiter, QUOTE_INSET, QUOTE_PADDING, true);
            default -> new Frame(delimiter, 0, 0, false);
        };
    }

    static Frame admonition(String delimiter) {
        return new Frame(delimiter, ADMONITION_INSET, ADMONITION_PADDING, true);
    }
}
