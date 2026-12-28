package eu.ciechanowiec.adocent.rule.markup.link;

import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupLine;
import eu.ciechanowiec.adocent.rule.markup.reading.MarkupReading;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Consecutive prose lines that one inline macro can span.
 *
 * <p>Asciidoctor substitutes inline macros over a whole paragraph, so a link whose text wraps onto
 * the next source line is still one link. A run therefore ends where a paragraph ends: at a blank
 * line, at a line outside prose, and at a line opening a list item, a heading, a table cell, a block
 * attribute list or a block delimiter. A line that carries no author wording, such as an attribute
 * entry or a bibliography entry, stands in a run of its own. An entry of an AsciiDoc bibliography
 * list, an item opening with a {@code [[[id]]]} anchor, is a run carrying no author wording
 * together with its wrapped lines, because the address it writes is the value it exists to carry.
 *
 * @param lines    the lines of the run, in source order
 * @param excluded whether the run is one line that carries no author wording
 */
record ProseRun(List<MarkupLine> lines, boolean excluded) {

    private static final Pattern OPENER = Pattern.compile(
        "^\\h*(?:[*.]+\\h|-\\h|={1,6}\\h|\\||\\[.*]\\h*$"
            + "|(?:-{2,}|={4,}|\\*{4,}|_{4,}|\\.{4,}|\\+{4,})\\h*$)"
    );

    private static final Pattern ENTRY = Pattern.compile("\\h*(?:\\*+|-|\\.+)\\h+\\[\\[\\[");

    private static final Pattern IMAGE = Pattern.compile("image::?[^\\s\\[\\]]+\\[[^]\\n]*]");

    private static final String BREAK = "\n";

    /**
     * Copies the lines so that the run stays the run it was read as.
     */
    ProseRun {
        lines = List.copyOf(lines);
    }

    @Override
    public List<MarkupLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Divides the prose of a document into runs.
     *
     * @param reading the document as markup rules read it
     * @return the runs, in source order
     */
    static List<ProseRun> in(MarkupReading reading) {
        Set<Integer> excluded = reading.excluded();
        List<ProseRun> runs = new ArrayList<>();
        List<MarkupLine> current = new ArrayList<>();
        List<MarkupLine> lines = reading.lines();
        for (int index = 0; index < lines.size(); index++) {
            read(lines.get(index), excluded.contains(index + 1), runs, current);
        }
        closed(runs, current, false);
        return List.copyOf(runs);
    }

    /**
     * Gives the run as the document writes it.
     *
     * @return the lines joined by line feeds
     */
    String written() {
        return this.lines().stream().map(MarkupLine::text).collect(Collectors.joining(BREAK));
    }

    /**
     * Gives the run with the monospaced spans of each line and every image macro blanked out.
     *
     * <p>An image macro names the address of a picture rather than a link, so neither its address
     * nor its alternative text is read as a link. A link written around an image still is one.
     *
     * @return the masked lines joined by line feeds, character for character as long as the run
     */
    String masked() {
        String masked = this.lines().stream().map(MarkupLine::codeMasked).collect(Collectors.joining(BREAK));
        return MarkupLine.blanked(masked, IMAGE);
    }

    /**
     * Gives the span of the character at one offset into the run.
     *
     * @param offset the zero-based offset into the joined run
     * @return the span of that character, stated against the line and file that write it
     */
    SourceSpan at(int offset) {
        int remaining = offset;
        List<MarkupLine> read = this.lines();
        int index = 0;
        while (index < read.size() - 1 && remaining > read.get(index).text().length()) {
            remaining -= read.get(index).text().length() + BREAK.length();
            index++;
        }
        return read.get(index).at(remaining + 1);
    }

    private static void read(MarkupLine line, boolean alone, List<ProseRun> runs, List<MarkupLine> current) {
        if (alone || !continues(line)) {
            closed(runs, current, false);
        }
        if (isWritten(line)) {
            current.add(line);
        }
        if (alone) {
            closed(runs, current, true);
        }
    }

    private static boolean isWritten(MarkupLine line) {
        return line.prose() && !line.text().isBlank();
    }

    private static boolean continues(MarkupLine line) {
        return isWritten(line) && !OPENER.matcher(line.text()).find();
    }

    private static void closed(List<ProseRun> runs, List<MarkupLine> current, boolean excluded) {
        if (!current.isEmpty()) {
            runs.add(new ProseRun(current, excluded || ENTRY.matcher(current.getFirst().text()).lookingAt()));
            current.clear();
        }
    }
}
