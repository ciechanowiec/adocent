package eu.ciechanowiec.adocent.rule.markup;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The anchors that name a section, and the section each line stands in.
 *
 * <p>A section is anchored by an anchor standing alone on the line above its heading, which makes an
 * anchor's meaning depend on what follows it rather than on the anchor itself. That distinction
 * decides two rules: a reference to the section a reader is already inside is pointless, and the
 * empty-bracket form of a reference renders a title only when its target is a section.
 *
 * <p>A line is named by its position among the lines read rather than by the number it was written
 * at, because expanding an include brings in lines that were numbered in another file and two files
 * number their lines alike.
 *
 * <p>Both readings are made once, when the sections are read off the lines, because a rule asks
 * about every line of the document and an answer worked out afresh for each line would cost the
 * whole document once per line.
 *
 * @param headings the positions of the lines that open a section, in the order they are written
 * @param named    the identifiers of the anchors naming each section, by the position of its heading
 */
record SectionAnchors(List<Integer> headings, Map<Integer, Set<String>> named) {

    /**
     * Copies both readings so that the sections stay the sections of the document they were read
     * from.
     */
    SectionAnchors {
        headings = List.copyOf(headings);
        named = Map.copyOf(named);
    }

    /**
     * Reads the sections off the lines of a document.
     *
     * @param lines the lines of the document, read as a markup rule reads them
     * @return the sections of that document
     */
    static SectionAnchors of(List<MarkupLine> lines) {
        return new SectionAnchors(headingsOf(lines), byHeading(lines));
    }

    /**
     * Gives the anchors naming the section that one line stands in.
     *
     * <p>The heading a line stands under is the last one written at or above it.
     *
     * @param position the zero-based position of the line among the lines read
     * @return the identifiers of the anchors standing above the heading of that section
     */
    Set<String> naming(int position) {
        return this.enclosing(position)
            .map(heading -> this.named().getOrDefault(heading, Set.of()))
            .orElseGet(Set::of);
    }

    /**
     * Gives the identifiers of every anchor that names a section.
     *
     * @return those identifiers
     */
    Set<String> ids() {
        return this.named()
            .values()
            .stream()
            .flatMap(Set::stream)
            .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * The headings are kept in the order they are written, so the last one not below a line is
     * found by searching for the line among them: a line that is a heading is found outright, and
     * any other line is told where it would be inserted, which is just past the heading above it.
     */
    private Optional<Integer> enclosing(int position) {
        int found = Collections.binarySearch(this.headings(), position);
        int above = found >= 0 ? found : -found - 2;
        return above >= 0 ? Optional.of(this.headings().get(above)) : Optional.empty();
    }

    private static List<Integer> headingsOf(List<MarkupLine> lines) {
        return IntStream.range(0, lines.size())
            .filter(position -> lines.get(position).heading().isPresent())
            .boxed()
            .toList();
    }

    /*
     * The anchors naming each section, by the position of the heading they name. Blank lines and
     * notation stand between an anchor and the heading it names as freely as nothing does, so the
     * headings are paired with what precedes them among the lines that carry wording.
     */
    private static Map<Integer, Set<String>> byHeading(List<MarkupLine> lines) {
        List<Integer> content = IntStream.range(0, lines.size())
            .boxed()
            .filter(position -> content(lines.get(position)))
            .toList();
        return IntStream.range(1, content.size())
            .boxed()
            .filter(index -> lines.get(content.get(index)).heading().isPresent())
            .filter(index -> !written(lines.get(content.get(index - 1))).isEmpty())
            .collect(
                Collectors.toUnmodifiableMap(
                    content::get, index -> written(lines.get(content.get(index - 1)))
                )
            );
    }

    /*
     * An anchor names the section whose heading follows it only when it stands alone on its line, so
     * a line that also carries wording names nothing.
     */
    private static Set<String> written(MarkupLine line) {
        return Optional.of(line)
            .filter(MarkupAnchors::standalone)
            .map(SectionAnchors::anchored)
            .orElseGet(Set::of);
    }

    private static Set<String> anchored(MarkupLine line) {
        return MarkupAnchors.on(line).filter(AnchorMark::resolves).map(AnchorMark::id)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean content(MarkupLine line) {
        return line.prose() && !line.token().isEmpty();
    }
}
