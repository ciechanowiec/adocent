package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.asciidoctor.Asciidoctor;
import org.asciidoctor.Attributes;
import org.asciidoctor.AttributesBuilder;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.ContentNode;
import org.asciidoctor.ast.Cursor;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.log.LogRecord;

/**
 * The one parse of the expanded sources that the whole document model is built from.
 *
 * <p>{@link Asciidoctor} reads the sources exactly once. The tree it returns is the model, and what it
 * complained about along the way is collected at the same time rather than being looked for again
 * later. The complaints are collected by handing the shared engine a handler for the length of the
 * parse, because a complaint belongs in the report a run writes and not on the error stream beside it.
 *
 * @param source     the expanded sources to parse
 * @param input      the document the sources were read from, relative to the project repository root
 * @param attributes the attributes set ahead of the sources, each outranking a declaration of the
 *                   same attribute in them
 */
record MarkupParse(DocumentSource source, Path input, Map<String, String> attributes) {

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
     * Keeps an unchangeable copy of the attributes.
     */
    MarkupParse {
        attributes = Map.copyOf(attributes);
    }

    MarkupParse(DocumentSource source, Path input) {
        this(source, input, Map.of());
    }

    /**
     * Parses the sources and collects what the parse complained about.
     *
     * @return the parsed tree, the attributes it resolved, and the complaints it raised
     */
    ParsedMarkup performed() {
        Collection<LogRecord> records = new ArrayList<>();
        StructuralNode root = new AsciidoctorEngine().loaded(this.source().text(), this.options(), records);
        return new ParsedMarkup(root, named(root), this.complaints(records));
    }

    /*
     * An attribute handed over without a trailing at sign is one the document cannot set again, which
     * is what lets a conversion profile decide the conditionals of a document that declares otherwise.
     */
    private Options options() {
        AttributesBuilder set = Attributes.builder();
        this.attributes().forEach(set::attribute);
        return Options.builder().sourcemap(true).safe(SafeMode.SAFE).attributes(set.build()).build();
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
            ).toList();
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
