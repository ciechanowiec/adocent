package eu.ciechanowiec.adocent.rule.markup;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * One link written on one line.
 *
 * <p>AsciiDoc writes a link either as an explicit macro or as a bare address carrying bracketed
 * text, and both forms are read the same way here. The text is recovered from the line as written
 * rather than from the masked view the macro was found in, because link text may itself hold a
 * monospaced span and the masked view has blanked it.
 *
 * @param line  the line the link is written on
 * @param macro the match of the link over the masked view of that line
 */
record LinkMacro(MarkupLine line, MatchResult macro) {

    static final Pattern LINK = Pattern.compile("(?:link:[^\\[\\]\\s]+|https?://[^\\[\\]\\s]+)\\[([^]]*)]");

    private static final String CARET = "^";

    private static final String ADDRESS = "http";

    private static final String MACRO = "link:";

    private static final char OPENING = '[';

    /**
     * Finds every link written on one line.
     *
     * @param line the line to read
     * @return the links, in the order the line writes them
     */
    static List<LinkMacro> in(MarkupLine line) {
        return LINK.matcher(line.codeMasked())
            .results()
            .map(macro -> new LinkMacro(line, macro))
            .toList();
    }

    /**
     * Gives the link text exactly as the line writes it.
     *
     * @return the text between the brackets, caret and surrounding spaces included
     */
    String written() {
        return this.line().text().substring(this.macro().start(1), this.macro().end(1));
    }

    /**
     * Gives the link text as a reader sees it.
     *
     * @return the text between the brackets, without the caret or the spaces around it
     */
    String shown() {
        String written = this.written();
        while (written.endsWith(CARET)) {
            written = written.substring(0, written.length() - CARET.length());
        }
        return written.strip();
    }

    /*
     * A link is outbound when it names an address rather than a document of this project, which the
     * README states as the whole test. The legacy rule instead asked whether the matched text itself
     * started with `http` (`m.group(0).startswith("http")`), which left `link:https://...[]` unchecked
     * even though it is as outbound as any bare address.
     */
    boolean outbound() {
        return this.target().startsWith(ADDRESS);
    }

    /**
     * Says whether the link text ends with the caret that opens the target in a new tab.
     *
     * @return whether the written text ends in a caret
     */
    boolean newTab() {
        return this.written().endsWith(CARET);
    }

    /**
     * Gives the one-based column the link starts at.
     *
     * @return that column
     */
    int column() {
        return this.macro().start() + 1;
    }

    private String target() {
        String whole = this.macro().group();
        String named = whole.substring(0, whole.indexOf(OPENING));
        return named.startsWith(MACRO) ? named.substring(MACRO.length()) : named;
    }
}
