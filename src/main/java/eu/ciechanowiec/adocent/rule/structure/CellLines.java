package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import eu.ciechanowiec.adocent.api.TableCell;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The lines of a table cell read as a document of their own.
 *
 * <p>One line of a table carries the markup of every cell of a row at once, so a list rule walking
 * the lines of a document reads a marker written in one cell as an item of the list the cell beside
 * it opened. That is why every line of a table is read as carrying no markup of its own. A cell
 * written as AsciiDoc does carry markup, though, and the parse says which lines belong to which
 * cell, so each of those cells is handed back here as the small document it is and a rule walks it
 * the way it walks the document around it.
 *
 * <p>Only a cell whose lines are its own is handed back. A cell sharing a line with the cell beside
 * it shares that line's markup with it, and a cell whose content opens on the line its marker is
 * written on hides that content behind the marker, where a rule reading the line would not find it.
 * Both are left to the reading that skips tables, which is what the specification says a structure
 * rule does with a table row.
 *
 * @param document the parsed document to read the cells of
 * @param lines    the lines of that document, as the rule reading them already holds them
 */
record CellLines(Document document, List<StructureLine> lines) {

    /*
     * A cell of a table written as AsciiDoc, which is the only kind that holds markup of its own.
     * The specifier may carry a span, an alignment and a repetition before the style letter.
     */
    private static final Pattern ASCIIDOC_CELL = Pattern.compile("^[\\d.+*^<>v]*a\\|$");

    private static final String COMMENT = "//";

    private static final int FIRST_COLUMN = 1;

    /**
     * Copies the lines so that the reading stays the reading it was made from.
     */
    CellLines {
        lines = List.copyOf(lines);
    }

    @Override
    public List<StructureLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives every table cell of the document as a document of its own.
     *
     * @return the lines of each cell that carries markup of its own, in the order the cells are
     *         written
     */
    List<List<StructureLine>> all() {
        Collection<List<StructureLine>> found = new ArrayList<>();
        for (TableCell cell : this.cells()) {
            this.read(cell).ifPresent(found::add);
        }
        return List.copyOf(found);
    }

    /*
     * A cell holding several blocks is named once by each of them, and the reading is of the cell
     * rather than of its blocks, so the cells are gathered in the order they are written and each of
     * them once.
     */
    private Set<TableCell> cells() {
        return new LinkedHashSet<>(this.document().body().cells());
    }

    private Optional<List<StructureLine>> read(TableCell cell) {
        return Optional.of(this.within(cell))
            .filter(_ -> cell.span().startColumn() == FIRST_COLUMN)
            .filter(written -> !written.isEmpty())
            .filter(written -> written.stream().allMatch(StructureLine::inTable))
            .filter(written -> this.opened(written.getFirst()))
            .map(CellLines::own);
    }

    /*
     * The lines of the cell, found by the file and the line each of them was written at rather than
     * by counting from the start of the expansion, because an included file contributes lines whose
     * numbers begin again at one. The parsed paragraph locations extend a cell span that the parser
     * shortened by dropping comments from its source text.
     */
    private List<StructureLine> within(TableCell cell) {
        SourceSpan span = cell.span();
        int last = this.document().body().paragraphs().stream()
            .filter(paragraph -> paragraph.cell().filter(cell::equals).isPresent())
            .mapToInt(paragraph -> paragraph.span().endLine())
            .max().orElse(span.endLine());
        return this.lines().stream()
            .filter(line -> covers(line, span.path(), span.startLine(), Math.max(last, span.endLine())))
            .toList();
    }

    private static boolean covers(StructureLine line, Path path, int from, int to) {
        SourceLine at = line.written();
        return at.path().equals(path) && at.number() >= from && at.number() <= to;
    }

    /*
     * The cell specifier stands alone above a cell whose content is its own, so a cell opened any
     * other way is one the parse placed at a column the author wrote something else at. What stands
     * between the two is stepped over: the parse drops a comment and a blank line before it reports
     * where the content of a cell begins, so the line the cell is reported at is not always the line
     * the specifier was written above.
     */
    private boolean opened(StructureLine first) {
        List<StructureLine> above = this.lines().stream()
            .filter(line -> line.written().path().equals(first.written().path()))
            .filter(line -> line.written().number() < first.written().number())
            .toList()
            .reversed();
        return above.stream()
            .dropWhile(CellLines::stepped)
            .findFirst()
            .filter(line -> ASCIIDOC_CELL.matcher(line.token()).matches())
            .isPresent();
    }

    /*
     * A comment and a blank line say nothing about which cell the content below them belongs to.
     */
    private static boolean stepped(StructureLine line) {
        String token = line.token();
        return token.isEmpty() || token.startsWith(COMMENT);
    }

    /*
     * Inside the cell the lines are the markup of the cell rather than the markup of a table, which
     * is what lets a rule read them at all. Everything else about them is what the sweep of the
     * document found, so a block opened inside the cell still nests as it was written.
     */
    private static List<StructureLine> own(List<StructureLine> written) {
        return written.stream()
            .map(
                line -> new StructureLine(
                    line.written(), line.wording(), line.excluded(), false, line.nesting()
                )
            )
            .toList();
    }
}
