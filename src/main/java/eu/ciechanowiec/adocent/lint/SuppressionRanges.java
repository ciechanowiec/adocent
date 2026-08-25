package eu.ciechanowiec.adocent.lint;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/*
 * The walk over the directives of one file that turns them into the stretches they cover.
 *
 * A range is opened by one directive and closed by another, so what a directive means depends on
 * what the directives before it left standing. That is a reading with a memory, and this is the one
 * place in the package that keeps one: the directives go in one at a time in the order they were
 * written, and the stretches come out once the file has been read to its end.
 */
final class SuppressionRanges {

    private final Path path;

    private final Map<String, Integer> open;

    private final List<CoveredLines> covered;

    SuppressionRanges(Path path) {
        this.path = path;
        this.open = new HashMap<>();
        this.covered = new ArrayList<>();
    }

    void read(SuppressionDirective directive) {
        directive.rules().forEach(
            rule -> directive.kind().applied(this, rule, directive.line())
        );
    }

    /*
     * The stretches the file ended up covering. Asking for them is what ends the file, so a range
     * still open when they are asked for is a range the file never closed.
     */
    List<CoveredLines> ranges() {
        this.open.entrySet().stream().findFirst().ifPresent(this::refuseOpen);
        return List.copyOf(this.covered);
    }

    void covering(String rule, int firstLine, int lastLine) {
        this.covered.add(new CoveredLines(rule, this.path, firstLine, lastLine));
    }

    void opened(String rule, int line) {
        Optional.ofNullable(this.open.put(rule, line)).ifPresent(
            already -> {
                throw new FailedRunException(
                    "The directive at %s:%d disables %s, whose range %s:%d already left open"
                        .formatted(this.path, line, rule, this.path, already)
                );
            }
        );
    }

    void closing(String rule, int line) {
        int opened = Optional.ofNullable(this.open.remove(rule)).orElseThrow(
            () -> new FailedRunException(
                "The directive at %s:%d enables %s, which no open range disables"
                    .formatted(this.path, line, rule)
            )
        );
        this.covered.add(new CoveredLines(rule, this.path, opened + 1, line - 1));
    }

    private void refuseOpen(Map.Entry<String, Integer> left) {
        throw new FailedRunException(
            "The directive at %s:%d disables %s, and %s ends with that range still open"
                .formatted(this.path, left.getValue(), left.getKey(), this.path)
        );
    }
}
