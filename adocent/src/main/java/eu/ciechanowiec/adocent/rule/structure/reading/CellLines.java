package eu.ciechanowiec.adocent.rule.structure.reading;

import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.parse.MarkupCell;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Each native AsciiDoc cell as its own source context, preserving original columns.
 *
 * @param parsed the parsed document
 * @param lines  the existing expanded structure reading
 */
public record CellLines(ParsedDocument parsed, List<StructureLine> lines) {

    public CellLines {
        lines = List.copyOf(lines);
    }

    /**
     * Gives independent native cell readings, including inline-opening cells.
     *
     * @return the cell source contexts
     */
    public List<List<StructureLine>> all() {
        return this.parsed().facts().structure().cells().stream()
            .map(this::read).toList();
    }

    private List<StructureLine> read(MarkupCell cell) {
        return IntStream.rangeClosed(cell.firstLine(), cell.lastLine())
            .mapToObj(number -> own(this.lines().get(number - 1), cell, number)).toList();
    }

    private static StructureLine own(StructureLine line, MarkupCell cell, int number) {
        int beginning = number == cell.firstLine() ? cell.cell().span().startColumn() - 1 : 0;
        int ending = number == cell.lastLine() ? cell.lastColumn() : line.written().text().length();
        String written = clipped(line.written().text(), beginning, ending);
        String wording = clipped(line.wording(), beginning, ending);
        return new StructureLine(
            new SourceLine(line.written().path(), line.written().number(), written),
            wording, line.excluded(), false, line.nesting()
        );
    }

    private static String clipped(String text, int beginning, int ending) {
        int start = Math.clamp(beginning, 0, text.length());
        int end = Math.clamp(ending, start, text.length());
        return " ".repeat(start) + text.substring(start, end) + " ".repeat(text.length() - end);
    }
}
