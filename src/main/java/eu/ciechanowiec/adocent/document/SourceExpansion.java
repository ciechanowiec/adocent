package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentElement;
import eu.ciechanowiec.adocent.api.DocumentSource;
import eu.ciechanowiec.adocent.api.RenderDiagnostic;
import eu.ciechanowiec.adocent.api.Severity;
import eu.ciechanowiec.adocent.api.SourceLine;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * The expansion of every include directive of one document into a single run of source lines.
 *
 * <p>adocent expands the directives itself rather than leaving them to Asciidoctor, because project
 * path safety has to be applied to an included file before anything parses it. A file the safety
 * check refuses is never opened, and the refusal is recorded where the directive was written instead.
 * Every line the expansion emits keeps naming the file and the line number it was written at, so
 * nothing about the sources is lost by flattening them.
 */
final class SourceExpansion {

    private static final Pattern DIRECTIVE = Pattern.compile("^include::([^\\[]+)\\[[^]]*]\\s*$");

    private static final int MAX_DEPTH = 64;

    private final ProjectRepository repository;

    private final List<SourceLine> lines;

    private final List<RenderDiagnostic> diagnostics;

    private final Set<Path> included;

    private final Deque<Path> open;

    SourceExpansion(ProjectRepository repository, SafePath input) {
        this.repository = repository;
        this.lines = new ArrayList<>();
        this.diagnostics = new ArrayList<>();
        this.included = new LinkedHashSet<>();
        this.open = new ArrayDeque<>();
        this.expand(input.value(), 0);
    }

    DocumentSource source() {
        return new DocumentSource(this.lines);
    }

    List<RenderDiagnostic> diagnostics() {
        return List.copyOf(this.diagnostics);
    }

    List<Path> includedFiles() {
        return List.copyOf(this.included);
    }

    private void expand(Path file, int depth) {
        this.open.push(file);
        Path relative = this.repository.root().relativize(file);
        List<String> texts = read(file);
        IntStream.range(0, texts.size())
            .forEach(index -> this.absorbed(new SourceLine(relative, index + 1, texts.get(index)), depth));
        this.open.pop();
    }

    private void absorbed(SourceLine line, int depth) {
        Matcher directive = DIRECTIVE.matcher(line.text());
        if (directive.matches()) {
            this.pull(line, directive.group(1).trim(), depth);
        } else {
            this.lines.add(line);
        }
    }

    private void pull(SourceLine line, String target, int depth) {
        this.resolved(line, target, depth)
            .ifPresent(
                file -> {
                    this.included.add(this.repository.root().relativize(file));
                    this.expand(file, depth + 1);
                }
            );
    }

    private Optional<Path> resolved(SourceLine line, String target, int depth) {
        Optional<Path> candidate = this.candidate(line, target);
        return this.refusal(candidate, depth)
            .map(reason -> this.refused(line, target, reason))
            .orElse(candidate);
    }

    /*
     * What forbids following a directive, and nothing when nothing does. A target the safety check
     * refused is never opened, so it is refused before the file it names is looked at.
     */
    private Optional<String> refusal(Optional<Path> candidate, int depth) {
        if (candidate.filter(Files::isRegularFile).isEmpty()) {
            return Optional.of(candidate.isEmpty() ? "leaves the project repository" : "names no readable file");
        }
        return candidate
            .filter(file -> depth >= MAX_DEPTH || this.open.contains(file))
            .map(_ -> "is included by the file it includes");
    }

    private Optional<Path> candidate(SourceLine line, String target) {
        Path including = this.repository.root().resolve(line.path());
        return Optional.ofNullable(including.getParent())
            .map(directory -> directory.resolve(target))
            .flatMap(this.repository::verified)
            .map(SafePath::value);
    }

    private Optional<Path> refused(DocumentElement line, String target, String reason) {
        this.diagnostics.add(
            new RenderDiagnostic(
                Severity.ERROR,
                "The included file %s %s".formatted(target, reason),
                line.span()
            )
        );
        return Optional.empty();
    }

    private static List<String> read(Path file) {
        try {
            return Files.readAllLines(file);
        } catch (IOException exception) {
            throw new FailedRunException(
                "The file %s cannot be read as UTF-8 text".formatted(file), exception
            );
        }
    }
}
