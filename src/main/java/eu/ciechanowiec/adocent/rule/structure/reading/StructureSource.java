package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Document;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The expanded sources of one document read the way a structure rule reads them.
 *
 * <p>The reading is one sweep that answers three questions at once, because each of them depends on
 * the ones before it. A delimiter written inside a verbatim block opens nothing, a table row is
 * found from delimiters that are themselves markup, and a heading written inside a delimited block
 * is content of that block rather than a section of the document. Sweeping once is what keeps the
 * three answers consistent with each other.
 *
 * @param parsed the parsed document to read the sources of
 */
record StructureSource(ParsedDocument parsed) {

    /*
     * The delimiters of the blocks that are not verbatim: an example, a sidebar, a quote, an open
     * block and a table. The verbatim delimiters are not among them because the author-written
     * wording view already reports every line of a verbatim block as one the document does not write
     * as wording.
     */
    private static final Pattern DELIMITER = Pattern.compile("={4,}|\\*{4,}|_{4,}|--|\\|={3,}");

    private static final String TABLE = "|=";

    /**
     * Gives every line of the expanded sources, in the order the document writes them.
     *
     * @return the lines, each read as a structure rule reads it
     */
    List<StructureLine> lines() {
        DocumentSource source = this.document().source();
        AuthorWording worded = new AuthorWording(this.parsed());
        Set<Integer> hidden = worded.excluded();
        List<SourceLine> written = source.lines();
        List<SourceLine> masked = worded.masked().lines();
        Collection<StructureLine> read = new ArrayList<>(written.size());
        Deque<String> blocks = new ArrayDeque<>();
        boolean table = false;
        for (int number = 1; number <= written.size(); number += 1) {
            SourceLine line = written.get(number - 1);
            boolean excluded = hidden.contains(number);
            String stripped = line.text().strip();
            boolean delimiter = delimiter(stripped, excluded);
            int nesting = stepped(blocks, stripped, delimiter);
            read.add(
                new StructureLine(line, masked.get(number - 1).text(), excluded, table, nesting)
            );
            table ^= opens(stripped, delimiter);
        }
        return List.copyOf(read);
    }

    /*
     * A line the author-written wording view leaves out is text the document shows rather than
     * markup it writes, so it opens and closes nothing.
     */
    private static boolean delimiter(CharSequence stripped, boolean excluded) {
        return !excluded && DELIMITER.matcher(stripped).matches();
    }

    /*
     * A delimiter is part of the block it opens or closes, so the line it stands on counts as
     * inside a block along with everything between the two.
     */
    private static int stepped(Deque<String> blocks, String token, boolean delimiter) {
        int before = blocks.size();
        if (delimiter) {
            turned(blocks, token);
        }
        return Math.max(before, blocks.size());
    }

    private static boolean opens(String stripped, boolean delimiter) {
        return delimiter && stripped.startsWith(TABLE);
    }

    /*
     * A delimiter closes the block it matches and opens one otherwise, which is what an AsciiDoc
     * block delimiter does: the same text opens and closes, and the innermost open block is the one
     * it can close.
     */
    private static void turned(Deque<String> blocks, String token) {
        if (token.equals(blocks.peek())) {
            blocks.pop();
        } else {
            blocks.push(token);
        }
    }

    private Document document() {
        return this.parsed().document();
    }
}
