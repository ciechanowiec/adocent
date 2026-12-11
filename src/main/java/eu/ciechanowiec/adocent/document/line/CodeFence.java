package eu.ciechanowiec.adocent.document.line;

import java.util.Optional;

/**
 * The line a fenced code block opens with, read as Asciidoctor reads it.
 *
 * <p>A fenced code block is the Markdown form of a listing block, and Asciidoctor renders it as one.
 * It opens with three backticks, which the language of the code may follow, as in {@code ```bash},
 * and it closes with three backticks alone. A fourth backtick opens nothing. The readers that find
 * the verbatim blocks of the sources by their delimiters read a fence here, so that all of them
 * agree about where its code begins and ends.
 *
 * @param line the line, with the whitespace around it removed
 */
record CodeFence(String line) {

    /**
     * The character a fence is drawn with.
     */
    static final char TICK = '`';

    /**
     * The line that closes a fenced code block, which is also how an opening line begins.
     */
    private static final String CLOSING = "```";

    /**
     * Gives the line that closes the fenced code block this line opens, when it opens one.
     *
     * @return three backticks when the line opens a fence, whatever language it names, and an empty
     *         result otherwise
     */
    Optional<String> closing() {
        return Optional.of(CLOSING).filter(_ -> this.opens());
    }

    /*
     * A fence opens with three backticks, alone or followed by anything but a fourth.
     */
    private boolean opens() {
        String text = this.line();
        return text.startsWith(CLOSING) && (text.length() == CLOSING.length() || text.charAt(CLOSING.length()) != TICK);
    }
}
