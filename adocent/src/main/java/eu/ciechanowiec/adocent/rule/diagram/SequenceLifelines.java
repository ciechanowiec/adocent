package eu.ciechanowiec.adocent.rule.diagram;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/**
 * Lifeline columns established by a pipe-only row beneath every written participant name.
 *
 * @param block the recognised drawing
 */
record SequenceLifelines(DiagramBlock block) {

    private static final Pattern NAMES = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*");

    private static final Pattern HEADER = Pattern.compile(
        " *[A-Za-z][A-Za-z0-9_-]*(?: {2,}[A-Za-z][A-Za-z0-9_-]*)+ *"
    );

    private static final Pattern PIPES = Pattern.compile("[ |]+");

    List<Integer> columns() {
        String header = this.block().line(0).written().text();
        if (!HEADER.matcher(header).matches()) {
            return List.of();
        }
        List<MatchResult> names = NAMES.matcher(header).results().toList();
        return this.block().lines().stream().skip(1)
            .filter(line -> PIPES.matcher(line.written().text()).matches())
            .map(line -> line.columnsOf('|')).filter(columns -> associated(columns, names))
            .findFirst().orElse(List.of());
    }

    private static boolean associated(List<Integer> columns, List<MatchResult> names) {
        return columns.size() == names.size() && names.stream().allMatch(
            name -> columns.stream().filter(column -> column >= name.start() && column < name.end()).count() == 1
        );
    }
}
