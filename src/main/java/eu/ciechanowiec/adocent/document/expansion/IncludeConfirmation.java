package eu.ciechanowiec.adocent.document.expansion;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.RenderDiagnostic;
import eu.ciechanowiec.adocent.facts.Severity;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Which written include directives Asciidoctor itself reaches while it parses the document.
 *
 * <p>adocent expands every directive it finds, but Asciidoctor passes over a directive written inside
 * a comment block or inside a conditional that does not hold, and it raises no warning about the tags
 * such a directive names. Which directives it reaches is settled by the parse itself, since a comment
 * block is recognized only among the blocks around it and a conditional only against the attributes
 * set before it, so the parse is asked rather than imitated.
 *
 * <p>The parse reads the input as written and meets each directive it reaches here. Every directive
 * is answered with the lines the expansion took for it, so the parse goes on through exactly the text
 * the expansion produced and no file is read by Asciidoctor. The occurrence a directive stands in is
 * told by the name its lines were handed over under, and its line by the position the parse reached
 * in them.
 */
final class IncludeConfirmation {

    private static final String OCCURRENCE = "adocent-include-occurrence-";

    private static final String NEWLINE = "\n";

    private static final String SEPARATOR = "/";

    private final List<String> names;

    private final List<List<String>> shown;

    private final List<List<Integer>> numbers;

    private final Map<IncludeDirective, Integer> followed;

    private final Set<IncludeDirective> reached;

    private final Map<IncludeDirective, List<RenderDiagnostic>> complaints;

    /**
     * Starts an empty record, whose first occurrence is to be the input itself.
     */
    IncludeConfirmation() {
        this.names = new ArrayList<>();
        this.shown = new ArrayList<>();
        this.numbers = new ArrayList<>();
        this.followed = new HashMap<>();
        this.reached = new HashSet<>();
        this.complaints = new LinkedHashMap<>();
    }

    /**
     * Records one occurrence of an included file.
     *
     * @param file    the file the lines were taken from
     * @param lines   the lines taken from the file, in the order they were taken, which for the input
     *                itself are all of its lines
     * @param written the one-based numbers those lines were written at
     * @return the number of the occurrence
     */
    int occurrence(Path file, List<String> lines, List<Integer> written) {
        this.names.add(String.valueOf(file.getFileName()));
        this.shown.add(List.copyOf(lines));
        this.numbers.add(List.copyOf(written));
        return this.shown.size() - 1;
    }

    /**
     * Records the occurrence a directive the expansion followed produced.
     *
     * @param occurrence the occurrence the directive was written in
     * @param line       the line it was written on
     * @param included   the occurrence of the file it included
     */
    void followed(int occurrence, int line, int included) {
        this.followed.put(new IncludeDirective(occurrence, line), included);
    }

    /**
     * Holds the complaints a reading raised about the tags a directive names until the parse has said
     * whether it reaches the directive.
     *
     * <p>A complaint is what Asciidoctor warns about when it reads the same directive, so it is placed
     * where the directive was written, at the warning severity, naming the file as the directive wrote
     * it. It is kept only once the parse is found to reach the directive, since Asciidoctor warns about
     * no directive in a comment block or in a conditional that does not hold.
     *
     * @param occurrence the occurrence the directive was written in
     * @param line       the line the directive was written on
     * @param target     the file as the directive wrote it
     * @param reading    what the directive took from the file and complained about
     * @return the one-based numbers of the lines the directive took
     */
    List<Integer> complained(int occurrence, SourceLine line, String target, TagReading reading) {
        reading.complaints().forEach(
            complaint -> this.complaints.computeIfAbsent(
                new IncludeDirective(occurrence, line.number()), _ -> new ArrayList<>()
            ).add(
                new RenderDiagnostic(
                    Severity.WARNING, "The included file %s %s".formatted(target, complaint), line.span()
                )
            )
        );
        return reading.numbers();
    }

    /**
     * Gives the held complaints about the directives Asciidoctor reaches, in the order they were held.
     *
     * <p>The input is parsed again, with the options every document is parsed with, only when a
     * complaint is held, since only a complaint needs the answer.
     *
     * @return the complaints about directives the parse reached
     */
    List<RenderDiagnostic> confirmed() {
        if (this.complaints.isEmpty()) {
            return List.of();
        }
        new AsciidoctorEngine().preprocessed(String.join(NEWLINE, this.shown.getFirst()), this::answered);
        return this.complaints.entrySet().stream()
            .filter(held -> this.reached.contains(held.getKey()))
            .flatMap(held -> held.getValue().stream())
            .toList();
    }

    /*
     * One directive the parse reached, told by the name of the lines it stands in and its position in
     * them, answered with the name and the text of the lines it includes, or with nothing.
     */
    private List<String> answered(String name, String position) {
        int occurrence = Optional.of(name)
            .filter(file -> file.startsWith(OCCURRENCE))
            .map(file -> Integer.parseInt(file.substring(OCCURRENCE.length(), file.indexOf(SEPARATOR))))
            .orElse(0);
        IncludeDirective directive = this.written(occurrence, Integer.parseInt(position));
        this.reached.add(directive);
        return Optional.ofNullable(this.followed.get(directive)).map(this::handed).orElse(List.of());
    }

    /*
     * The directive at one position of the lines an occurrence was handed over as. The parse reaches a
     * directive only on a line of what it was handed, so the position always names one of them.
     */
    private IncludeDirective written(int occurrence, int position) {
        return new IncludeDirective(occurrence, this.numbers.get(occurrence).get(position - 1));
    }

    /*
     * The lines are handed over under a name that numbers the occurrence and ends in the name of the
     * file they were taken from, because Asciidoctor reads the directives in included lines only when
     * that name has an AsciiDoc extension, and a directive written in a code file stays a line of code.
     */
    private List<String> handed(int included) {
        return List.of(
            OCCURRENCE + included + SEPARATOR + this.names.get(included), String.join(NEWLINE, this.shown.get(included))
        );
    }
}
