package eu.ciechanowiec.adocent.rule.markup;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every anchor the document declares.
 *
 * <p>Three rules ask a question that only the whole set of anchors answers: whether a reference
 * resolves, whether a reference points at the section it stands in, and whether an empty-bracket
 * reference points at a section. Gathering the anchors once, in one place, is what keeps the three
 * of them from resolving the same reference against three different readings of the document.
 *
 * @param lines the lines of the document, read as a markup rule reads them
 */
record MarkupAnchors(List<MarkupLine> lines) {

    /*
     * The negative lookarounds keep a bibliography anchor `[[[id]]]` from half-matching as a block
     * anchor whose identifier opens with a stray bracket. The citation rules own the triple form.
     */
    private static final Pattern BLOCK = Pattern.compile("(?<![\\[\\\\])\\[\\[(?!\\[)([^],]+)(,)?");

    private static final Pattern INLINE = Pattern.compile("(?<!\\\\)\\[#([\\p{Alnum}_-]+)(,)?");

    private static final Pattern MACRO = Pattern.compile("(?<![\\w\\\\])anchor:([\\p{Alnum}_-]+)\\[([^]\\n]*)]");

    private static final Pattern STANDALONE = Pattern.compile(
        "^\\s*(?:\\[\\[(?!\\[)[^]]+]]|\\[#[\\p{Alnum}_-]+])\\s*$"
    );

    /**
     * Copies the lines so that the anchors stay the anchors of the document they were read from.
     */
    MarkupAnchors {
        lines = List.copyOf(lines);
    }

    @Override
    public List<MarkupLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives every anchor the document declares, in the order it declares them.
     *
     * @return the anchors
     */
    List<AnchorMark> all() {
        return this.lines().stream().filter(MarkupLine::prose).flatMap(MarkupAnchors::on).toList();
    }

    /**
     * Gives the identifiers of every anchor the document declares.
     *
     * @return the declared identifiers
     */
    Set<String> ids() {
        return this.all().stream().map(AnchorMark::id).collect(Collectors.toUnmodifiableSet());
    }

    /**
     * Gives every anchor written on one line.
     *
     * @param line the line to read
     * @return the anchors written on it, in the order they are written
     */
    static Stream<AnchorMark> on(MarkupLine line) {
        String masked = line.markupMasked();
        return Stream.of(BLOCK, INLINE, MACRO)
            .flatMap(pattern -> pattern.matcher(masked).results())
            .map(match -> mark(line, match));
    }

    /**
     * Says whether a line holds nothing but an anchor.
     *
     * <p>An anchor that stands alone on a line anchors whatever follows it, which is how a section is
     * anchored: the anchor goes on the line above the heading.
     *
     * @param line the line to read
     * @return whether the line is written as an anchor and nothing else
     */
    static boolean standalone(MarkupLine line) {
        return STANDALONE.matcher(line.codeMasked()).matches();
    }

    private static AnchorMark mark(MarkupLine line, MatchResult match) {
        return new AnchorMark(
            line, match.start() + 1, match.group(1), Optional.ofNullable(match.group(2)).isPresent()
        );
    }
}
