package eu.ciechanowiec.adocent.rule.markup;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.SequencedCollection;

/**
 * One verbatim block, read as the run of lines it occupies.
 *
 * <p>The run holds the delimiter lines as well as the content between them, because a run is found
 * by sweeping the lines rather than by walking the parsed tree, and the delimiters are what mark
 * where the run opens and closes.
 *
 * @param lines the lines of the run, in the order the document writes them
 */
record VerbatimRun(List<MarkupLine> lines) {

    private static final String INDENT = " ";

    private static final int DELIMITERS = 2;

    /**
     * Copies the lines so that a run stays the run it was swept as.
     */
    VerbatimRun {
        lines = List.copyOf(lines);
    }

    /**
     * Sweeps a document into its verbatim runs.
     *
     * @param read every line of the document, in the order the document writes them
     * @return the runs, in the order the document writes them
     */
    static List<VerbatimRun> in(Iterable<MarkupLine> read) {
        Collection<VerbatimRun> swept = new ArrayList<>();
        List<MarkupLine> run = new ArrayList<>();
        for (MarkupLine line : read) {
            stepped(swept, run, line);
        }
        closed(swept, run);
        return List.copyOf(swept);
    }

    /*
     * The run is closed before the line that broke it is read, so a line that opens a run of its own
     * joins the run that has just been started rather than the one that has just been closed.
     */
    private static void stepped(
        Collection<VerbatimRun> swept, List<MarkupLine> run, MarkupLine line
    ) {
        if (broken(run, line)) {
            closed(swept, run);
            run.clear();
        }
        if (line.block().verbatim()) {
            run.add(line);
        }
    }

    /**
     * Gives the lines of the run that carry content.
     *
     * @return the non-blank lines standing between the delimiters
     */
    List<MarkupLine> content() {
        return this.lines()
            .stream()
            .skip(1)
            .limit(Math.max(0, this.lines().size() - DELIMITERS))
            .filter(line -> !line.text().isBlank())
            .toList();
    }

    /**
     * Gives how deeply the whole run is indented.
     *
     * @return the leading spaces of the shallowest content line, when the run carries content
     */
    Optional<Integer> indent() {
        return this.content().stream().map(VerbatimRun::leading).min(Integer::compareTo);
    }

    /*
     * A run ends where the verbatim lines stop and where one verbatim block gives way to another of
     * a different kind, because a listing block and a literal block are read by different rules.
     */
    private static boolean broken(SequencedCollection<MarkupLine> run, MarkupLine line) {
        boolean switched = !run.isEmpty() && run.getLast().block() != line.block();
        return !line.block().verbatim() || switched;
    }

    private static void closed(Collection<VerbatimRun> swept, List<MarkupLine> run) {
        if (!run.isEmpty()) {
            swept.add(new VerbatimRun(run));
        }
    }

    private static int leading(MarkupLine line) {
        String text = line.text();
        int depth = 0;
        while (depth < text.length() && text.startsWith(INDENT, depth)) {
            depth += 1;
        }
        return depth;
    }
}
