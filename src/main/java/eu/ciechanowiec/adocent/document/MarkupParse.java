package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.api.SourceSpan;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.log.LogHandler;
import org.asciidoctor.log.LogRecord;

/**
 * The one parse of the expanded sources that the whole document model is built from.
 *
 * <p>{@link Asciidoctor} reads the sources exactly once. The tree it returns is the model, and what it
 * complained about along the way is collected at the same time rather than being looked for again
 * later. Its own logger is silenced first, because a complaint belongs in the report a run writes and
 * not on the error stream beside it.
 *
 * @param source the expanded sources to parse
 * @param input  the document the sources were read from, relative to the project repository root
 */
record MarkupParse(DocumentSource source, Path input) {

    private static final Asciidoctor ASCIIDOCTOR = Asciidoctor.Factory.create();

    private static final Logger ASCIIDOCTOR_LOG = Logger.getLogger("asciidoctor");

    /*
     * What a complaint of each severity is reported as. A severity the table does not name is one
     * the parse merely traced, and a trace is not a finding. The parser names its severities with
     * the name this package names its own with, so a complaint is looked up by the name of the
     * severity it was raised at rather than by the severity itself.
     */
    private static final Map<String, Severity> REPORTED = Map.of(
        "WARN", Severity.WARNING,
        "ERROR", Severity.ERROR,
        "FATAL", Severity.ERROR
    );

    /**
     * Parses the sources and collects what the parse complained about.
     *
     * @return the parsed tree, the attributes it resolved, and the complaints it raised
     */
    ParsedMarkup performed() {
        ASCIIDOCTOR_LOG.setLevel(Level.OFF);
        List<LogRecord> records = new ArrayList<>();
        LogHandler collector = records::add;
        ASCIIDOCTOR.registerLogHandler(collector);
        StructuralNode root = ASCIIDOCTOR.load(this.source().text(), options());
        ASCIIDOCTOR.unregisterLogHandler(collector);
        return new ParsedMarkup(root, named(root), this.complaints(records));
    }

    private static Options options() {
        return Options.builder().sourcemap(true).safe(SafeMode.SAFE).build();
    }

    private static Map<String, String> named(ContentNode root) {
        Map<String, Object> resolved = root.getAttributes();
        return resolved.entrySet().stream().collect(
            Collectors.toMap(Map.Entry::getKey, entry -> String.valueOf(entry.getValue()))
        );
    }

    private List<RenderDiagnostic> complaints(Collection<LogRecord> records) {
        return records.stream()
            .flatMap(
                raised -> Optional.ofNullable(REPORTED.get(raised.getSeverity().name()))
                    .map(severity -> this.complaint(raised, severity))
                    .stream()
            )
            .toList();
    }

    private RenderDiagnostic complaint(LogRecord raised, Severity severity) {
        return new RenderDiagnostic(
            severity,
            raised.getMessage(),
            this.spanAt(Optional.ofNullable(raised.getCursor()).map(Cursor::getLineNumber).orElse(1))
        );
    }

    /*
     * A document whose every line was an include the safety check refused holds no line to place a
     * complaint on, and the input itself is then the only place left to name.
     */
    private SourceSpan spanAt(int line) {
        return this.source().lines().stream()
            .skip(Math.max(0, Math.min(line, this.source().count()) - 1))
            .findFirst()
            .map(SourceLine::span)
            .orElseGet(() -> new SourceSpan(this.input(), 1, 1, 1, 1));
    }
}
