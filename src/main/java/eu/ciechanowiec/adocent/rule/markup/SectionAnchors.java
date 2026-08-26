package eu.ciechanowiec.adocent.rule.markup;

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
 * @param lines the lines of the document, read as a markup rule reads them
 */
record SectionAnchors(List<MarkupLine> lines) {

    /**
     * Copies the lines so that the sections stay the sections of the document they were read from.
     */
    SectionAnchors {
        lines = List.copyOf(lines);
    }

    @Override
    public List<MarkupLine> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Gives the anchors naming the section that one line stands in.
     *
     * @param position the zero-based position of the line among the lines read
     * @return the identifiers of the anchors standing above the heading of that section
     */
    Set<String> naming(int position) {
        Map<Integer, Set<String>> named = this.byHeading();
        return this.enclosing(position)
            .map(heading -> named.getOrDefault(heading, Set.of()))
            .orElseGet(Set::of);
    }

    /**
     * Gives the identifiers of every anchor that names a section.
     *
     * @return those identifiers
     */
    Set<String> ids() {
        return this.byHeading()
            .values()
            .stream()
            .flatMap(Set::stream)
            .collect(Collectors.toUnmodifiableSet());
    }

    /*
     * The heading a line stands under is the last one written at or above it, and the headings are
     * read in the order the document writes them, so the last one that is not below the line wins.
     */
    private Optional<Integer> enclosing(int position) {
        return IntStream.rangeClosed(0, position)
            .boxed()
            .filter(index -> this.lines().get(index).heading().isPresent())
            .reduce((_, nearer) -> nearer);
    }

    /*
     * The anchors naming each section, by the position of the heading they name. Blank lines and
     * notation stand between an anchor and the heading it names as freely as nothing does, so the
     * headings are paired with what precedes them among the lines that carry wording.
     */
    private Map<Integer, Set<String>> byHeading() {
        List<Integer> content = IntStream.range(0, this.lines().size())
            .boxed()
            .filter(position -> content(this.lines().get(position)))
            .toList();
        return IntStream.range(1, content.size())
            .boxed()
            .filter(index -> this.lines().get(content.get(index)).heading().isPresent())
            .filter(index -> !this.written(content.get(index - 1)).isEmpty())
            .collect(
                Collectors.toUnmodifiableMap(
                    content::get, index -> this.written(content.get(index - 1))
                )
            );
    }

    /*
     * An anchor names the section whose heading follows it only when it stands alone on its line, so
     * a line that also carries wording names nothing.
     */
    private Set<String> written(int position) {
        return Optional.of(this.lines().get(position))
            .filter(MarkupAnchors::standalone)
            .map(SectionAnchors::anchored)
            .orElseGet(Set::of);
    }

    private static Set<String> anchored(MarkupLine line) {
        return MarkupAnchors.on(line).map(AnchorMark::id).collect(Collectors.toUnmodifiableSet());
    }

    private static boolean content(MarkupLine line) {
        return line.prose() && !line.token().isEmpty();
    }
}
