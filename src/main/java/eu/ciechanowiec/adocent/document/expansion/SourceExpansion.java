package eu.ciechanowiec.adocent.document.expansion;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import eu.ciechanowiec.adocent.facts.DocumentElement;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.SafePath;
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

/**
 * The expansion of every include directive of one document into a single run of source lines.
 *
 * <p>adocent expands the directives itself rather than leaving them to Asciidoctor, because project
 * path safety has to be applied to an included file before anything parses it. A file the safety
 * check refuses is never opened, and the refusal is recorded where the directive was written instead.
 * Every line the expansion emits keeps naming the file and the line number it was written at, so
 * nothing about the sources is lost by flattening them.
 *
 * <p>What a directive asks for is read as well as where it points. A directive selecting part of a
 * file contributes that part and no more, because the document is what the directives incorporate
 * rather than every file they name, and a run checking the unselected remainder would raise findings
 * against text no reader ever meets. A selector adocent cannot honor is refused where the directive
 * was written rather than passed over.
 * A level offset the directive asks for is set around the lines it takes, as {@link LevelOffset}
 * describes, so that a chapter written with its own document title reads as a section here.
 *
 * <p>A directive is replaced by what it takes, so its own line stands nowhere among the expanded
 * lines. It is still a line its author wrote, and a check of the written lines as such has to read it
 * too, so every directive line the expansion meets is kept beside the expanded lines.
 */
public final class SourceExpansion {

    private static final Pattern DIRECTIVE = Pattern.compile("^include::([^\\[]+)\\[([^]]*)]\\s*$");

    private static final int MAX_DEPTH = 64;

    private final ProjectRepository repository;

    private final ExpandedLines lines;

    private final List<RenderDiagnostic> diagnostics;

    private final Set<Path> included;

    private final Deque<Path> open;

    private final Deque<Integer> occurrences;

    private final IncludeConfirmation confirmation;

    /**
     * Prepares the expansion of one document.
     *
     * @param repository the project repository every included file must lie inside
     * @param input      the document whose include directives are expanded
     */
    public SourceExpansion(ProjectRepository repository, SafePath input) {
        this.repository = repository;
        this.lines = new ExpandedLines();
        this.diagnostics = new ArrayList<>();
        this.included = new LinkedHashSet<>();
        this.open = new ArrayDeque<>();
        this.occurrences = new ArrayDeque<>();
        this.confirmation = new IncludeConfirmation();
        List<String> texts = new IncludedText(input.value()).lines();
        this.expand(input.value(), texts, 0, IncludeSelection.of("").reading(texts).numbers());
        this.diagnostics.addAll(this.confirmation.confirmed());
    }

    /**
     * The expanded lines and the directive lines they replaced, handed on as one value, since each
     * reader of an expansion wants the one or the other of what it wrote rather than how it walked.
     *
     * @return what the expansion wrote
     */
    @SuppressFBWarnings(
        justification = "Only the expansion package writes the lines, so a reader in any other package only reads them",
        value = "EI_EXPOSE_REP"
    )
    public ExpandedLines written() {
        return this.lines;
    }

    /**
     * Gives the complaints raised while the sources were expanded.
     *
     * @return the complaints, in the order they were raised
     */
    public List<RenderDiagnostic> diagnostics() {
        return List.copyOf(this.diagnostics);
    }

    /**
     * Gives the files the expansion included.
     *
     * @return the included files, in the order they were first included
     */
    public List<Path> includedFiles() {
        return List.copyOf(this.included);
    }

    /*
     * Every expansion of a file is one occurrence of it, recorded with the lines it took so that the
     * directives written in it can later be told apart from those of another occurrence of the file.
     */
    private int expand(Path file, List<String> texts, int depth, List<Integer> numbers) {
        List<String> taken = numbers.stream().map(number -> texts.get(number - 1)).toList();
        int occurrence = this.confirmation.occurrence(file, taken, numbers);
        this.open.push(file);
        this.occurrences.push(occurrence);
        Path relative = this.repository.root().relativize(file);
        numbers.forEach(number -> this.absorbed(new SourceLine(relative, number, texts.get(number - 1)), depth));
        this.occurrences.pop();
        this.open.pop();
        return occurrence;
    }

    private void absorbed(SourceLine line, int depth) {
        Matcher directive = DIRECTIVE.matcher(line.text());
        if (directive.matches()) {
            this.lines.replaced(line);
            this.pull(line, directive.group(1).trim(), IncludeSelection.of(directive.group(2)), depth);
        } else {
            this.lines.emitted(line);
        }
    }

    private void pull(SourceLine line, String target, IncludeSelection selection, int depth) {
        this.resolved(line, target, selection, depth)
            .ifPresent(
                file -> {
                    this.included.add(this.repository.root().relativize(file));
                    int occurrence = this.occurrences.element();
                    List<String> texts = new IncludedText(file).lines();
                    List<Integer> numbers = this.confirmation.complained(
                        occurrence, line, target, selection.reading(texts)
                    );
                    Optional<String> closing = LevelOffset.closing(
                        selection, this.lines.texts()
                    );
                    LevelOffset.opening(selection).ifPresent(entry -> this.framed(line, entry, ""));
                    int expanded = this.expand(file, texts, depth + 1, numbers);
                    closing.ifPresent(entry -> this.framed(line, "", entry));
                    this.confirmation.followed(occurrence, line.number(), expanded);
                }
            );
    }

    /*
     * A directive asking for a level offset is expanded as Asciidoctor expands it: an entry setting the
     * offset and a blank line stand before the taken lines, and a blank line and an entry restoring
     * the offset in force before the directive stand after them. Each of these lines is placed where
     * the directive was written, since the directive is what wrote them.
     */
    private void framed(SourceLine line, String first, String second) {
        this.lines.emitted(new SourceLine(line.path(), line.number(), first));
        this.lines.emitted(new SourceLine(line.path(), line.number(), second));
    }

    private Optional<Path> resolved(SourceLine line, String target, IncludeSelection selection, int depth) {
        Optional<Path> candidate = this.candidate(line, target);
        return this.refusal(candidate, selection, depth)
            .map(reason -> this.refused(line, target, reason))
            .orElse(candidate);
    }

    /*
     * What forbids following a directive, and nothing when nothing does. A target the safety check
     * refused is never opened, so it is refused before the file it names is looked at. A selector
     * adocent cannot honor forbids the directive in the same way and for the same reason: what the
     * expansion cannot reproduce exactly, it does not reproduce approximately.
     */
    private Optional<String> refusal(Optional<Path> candidate, IncludeSelection selection, int depth) {
        if (candidate.filter(Files::isRegularFile).isEmpty()) {
            return Optional.of(candidate.isEmpty() ? "leaves the project repository" : "names no readable file");
        }
        return selection.unsupported().or(
            () -> candidate.filter(file -> depth >= MAX_DEPTH || this.open.contains(file))
                .map(_ -> "is included by the file it includes")
        );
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
}
