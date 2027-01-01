package eu.ciechanowiec.adocent.document.inline;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Native-supported xref and angle notation with wrapped display text and retained offsets.
 *
 * @param written one source context, with its original line breaks
 */
public record CrossReferences(String written) {

    private static final Pattern MACRO = Pattern.compile(
        "(?<![\\p{L}\\p{N}_\\\\])xref:([\\p{L}\\p{N}_#/.:{][^\\[\\x00]*?)\\[((?:\\\\.|[^]\\\\\\x00])*+)]"
    );

    private static final Pattern ANGLE = Pattern.compile(
        "(?<!\\\\)<<([\\p{L}\\p{N}_#/.:{][^,>\\x00]*)(?:,([^>\\x00]*))?>>"
    );

    private static final Pattern BLOCK_BREAK = Pattern.compile("\\n[ \\t]*\\n");

    /**
     * Reads live references without changing their text or original source offsets.
     *
     * @return occurrences in source order
     */
    public List<CrossReference> all() {
        return this.naming() ? this.read(new ReferenceCode(this.protectedText()).masked()) : List.of();
    }

    /**
     * Reads a whole source using native owners for both literal shielding and reference containment.
     *
     * @param boundaries the native source contexts in the same expanded offset space
     * @return supported occurrences inside their original owners
     */
    public List<CrossReference> all(ReferenceBoundaries boundaries) {
        return this.read(boundaries.codeMasked(this.protectedText())).stream().filter(boundaries::allows).toList();
    }

    /*
     * A text that holds neither notation names nothing, and most texts asked about hold neither, so the
     * passthroughs and the code of such a text are not searched for.
     */
    private boolean naming() {
        return this.written().contains("xref:") || this.written().contains("<<");
    }

    private String protectedText() {
        return BLOCK_BREAK.matcher(AnchorDeclarations.withoutPassthrough(this.written()))
            .replaceAll(match -> "\0".repeat(match.group().length()));
    }

    private List<CrossReference> read(String masked) {
        return Stream.concat(
            MACRO.matcher(masked).results().map(match -> this.reference(match, true)),
            ANGLE.matcher(masked).results().map(match -> this.reference(match, false))
        ).sorted(Comparator.comparingInt(CrossReference::start)).toList();
    }

    private CrossReference reference(MatchResult match, boolean macro) {
        return new CrossReference(
            this.written().substring(match.start(1), match.end(1)),
            Optional.ofNullable(match.group(2))
                .map(_ -> this.written().substring(match.start(2), match.end(2))).orElse(""),
            macro, match.start(), match.end()
        );
    }
}
