package eu.ciechanowiec.adocent.report;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What a lint run shows the person who asked for it.
 *
 * <p>The findings are grouped by the file they were raised against, because a document expands every
 * file it includes and a reader fixing what a run found works one file at a time. Within a file the
 * findings keep the order the run wrote them, which is the order of the source.
 *
 * <p>The report closes with what a reader wants after having read it: how many findings there are, how
 * many of them stop a build, and how long the run took. The last of those is why the summary exists at
 * all, since a run of this kind is long enough that a reader wonders afterwards whether it was.
 *
 * @param findings the findings the run raised, in the order it wrote them
 * @param document the document the run was asked about
 * @param elapsed  how long the run took
 */
public record FindingsReport(List<ReportedFinding> findings, String document, Elapsed elapsed) {

    private static final String INDENT = "  ";

    private static final String BREAK = "\n";

    private static final String NOTHING = "";

    private static final String SEPARATOR = ", ";

    private static final String FINDING = "finding";

    private static final String ERROR = "error";

    private static final String WARNING = "warning";

    private static final long NONE = 0;

    /**
     * Copies the findings so that a report states the findings it was written from.
     */
    public FindingsReport {
        findings = List.copyOf(findings);
    }

    @Override
    public List<ReportedFinding> findings() {
        return List.copyOf(this.findings);
    }

    /**
     * Writes the report.
     *
     * @param decoration how the stream the report goes to is written
     * @return the whole report, without a line break at its end
     */
    public String text(Decoration decoration) {
        return Stream.concat(this.groups(decoration), this.summary(decoration))
            .collect(Collectors.joining(BREAK));
    }

    private Stream<String> groups(Decoration decoration) {
        Column place = Column.of(this.findings().stream().map(ReportedFinding::location));
        return this.grouped().entrySet().stream()
            .flatMap(group -> written(decoration, place, group));
    }

    private static Stream<String> written(
        Decoration decoration, Column place, Map.Entry<String, List<ReportedFinding>> group
    ) {
        return Stream.of(
            Stream.of(decoration.bold(group.getKey())),
            group.getValue().stream().flatMap(found -> new FindingEntry(found, place).lines(decoration)),
            Stream.of(NOTHING)
        ).flatMap(lines -> lines);
    }

    private Map<String, List<ReportedFinding>> grouped() {
        return this.findings().stream().collect(
            Collectors.groupingBy(
                ReportedFinding::path, LinkedHashMap::new, Collectors.toList()
            )
        );
    }

    private Stream<String> summary(Decoration decoration) {
        return Stream.of(
            this.verdict(decoration),
            decoration.faint(INDENT + "Lint took %s".formatted(this.elapsed().written()))
        );
    }

    private String verdict(Decoration decoration) {
        if (this.findings().isEmpty()) {
            return decoration.succeeded()
                + decoration.green("No findings in %s".formatted(this.document()));
        }
        String stated = "%s in %s: %s".formatted(
            new Counted(this.findings().size(), FINDING).written(), this.document(), this.weights()
        );
        return this.errors() == NONE
            ? decoration.warned() + decoration.yellow(stated)
            : decoration.failed() + decoration.red(stated);
    }

    /*
     * A kind of finding the run did not raise is left out of the summary rather than written with a
     * zero, because a reader counts what is there and a zero is one more thing to read past.
     */
    private String weights() {
        return Stream.of(
            new Counted(this.errors(), ERROR),
            new Counted(this.findings().size() - this.errors(), WARNING)
        )
            .filter(counted -> counted.amount() > NONE)
            .map(Counted::written)
            .collect(Collectors.joining(SEPARATOR));
    }

    private long errors() {
        return this.findings().stream().filter(ReportedFinding::weighs).count();
    }
}
