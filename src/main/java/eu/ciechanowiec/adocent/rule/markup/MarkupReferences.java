package eu.ciechanowiec.adocent.rule.markup;

import eu.ciechanowiec.adocent.document.AnchorDeclarations;
import eu.ciechanowiec.adocent.document.AnchorIdentifier;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Every cross-reference the document makes to a place inside itself.
 *
 * <p>A reference to another file is left out: it names a document this one cannot resolve against,
 * and none of the rules that read this is about it. What is left is the set of references whose
 * targets the document itself either declares or fails to declare.
 *
 * @param lines the lines of the document, read as a markup rule reads them
 */
record MarkupReferences(List<MarkupLine> lines) {

    private static final Pattern MACRO = Pattern.compile(
        "(?<![\\w\\\\])xref:(#?" + AnchorIdentifier.TOKEN + ")\\[([^]\\n]*)]"
    );

    private static final Pattern ANGLE = Pattern.compile("(?<!\\\\)<<(" + AnchorIdentifier.TOKEN + ")(?=,|>>)");

    /**
     * Copies the lines so that the references stay the references of the document they were read from.
     */
    MarkupReferences {
        lines = List.copyOf(lines);
    }

    @Override
    public List<MarkupLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives every reference the document makes, in the order it makes them.
     *
     * @return the references
     */
    List<ReferenceMark> all() {
        String raw = this.lines().stream().map(line -> line.prose() ? line.text() : "\0".repeat(line.text().length()))
            .collect(Collectors.joining("\n"));
        String[] protectedLines = AnchorDeclarations.withoutPassthrough(raw).split("\n", -1);
        return IntStream.range(0, this.lines().size()).filter(index -> this.lines().get(index).prose())
            .mapToObj(index -> on(this.lines().get(index), MarkupLine.codeMasked(protectedLines[index])))
            .flatMap(stream -> stream).toList();
    }

    /**
     * Gives every reference written on one line.
     *
     * @param line the line to read
     * @return the references written on it, in the order they are written
     */
    static Stream<ReferenceMark> on(MarkupLine line) {
        return on(line, line.markupMasked());
    }

    private static Stream<ReferenceMark> on(MarkupLine line, String masked) {
        return Stream.concat(
            MACRO.matcher(masked)
                .results()
                .filter(MarkupReferences::local)
                .map(match -> macro(line, match)),
            ANGLE.matcher(masked)
                .results()
                .map(match -> new ReferenceMark(line, match.start() + 1, match.group(1), false, ""))
        );
    }

    private static ReferenceMark macro(MarkupLine line, MatchResult match) {
        String written = match.group(1);
        return new ReferenceMark(
            line, match.start() + 1, written.startsWith("#") ? written.substring(1) : written, true,
            line.text().substring(match.start(2), match.end(2))
        );
    }

    private static boolean local(MatchResult match) {
        String target = match.group(1);
        boolean unqualified = !target.contains(".") && !target.contains(":");
        return target.startsWith("#") || unqualified;
    }
}
