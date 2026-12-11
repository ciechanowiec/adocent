package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.document.line.MarkupBlock;
import eu.ciechanowiec.adocent.document.line.SourceContexts;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Reference;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The anchors and cross references written inline in a document.
 *
 * <p>Neither of these is a node of the parsed tree: the parser records an anchor in a catalog without
 * a place and drops a cross reference into converted output. Both are therefore read from the
 * retained sources, which is also what keeps a finding about one of them pointing at the file, line
 * and column it was written at.
 *
 * @param scan       the sweep of the sources the markup is read from
 * @param boundaries native ownership guards for complete reference occurrences
 */
public record InlineMarkup(SourceScan scan, ReferenceBoundaries boundaries) {

    /**
     * Gives every anchor the document declares.
     *
     * @return the anchors, in the order they are written
     */
    public List<Anchor> anchors() {
        return new SourceContexts(this.scan().source()).lines().stream()
            .filter(context -> context.block() == MarkupBlock.PROSE)
            .flatMap(context -> new AnchorDeclarations(context.written()).all().stream())
            .flatMap(declaration -> declaration.anchor().stream()).toList();
    }

    /**
     * Gives every cross reference the document makes, in either of the two forms it may be written in.
     *
     * @param declared the anchor IDs the document declares, against which each reference is resolved
     * @return the references, in the order they are written
     */
    public List<Reference> references(Collection<String> declared) {
        DocumentSource source = this.scan().source();
        if (source.count() == 0) {
            return List.of();
        }
        SourceFragment fragment = new SourceFragment(
            source, 1, 1, source.count(), source.at(source.count()).text().length()
        );
        String masked = IntStream.rangeClosed(1, source.count()).mapToObj(
            line -> this.scan().skipped().contains(line) ? "\0".repeat(source.at(line).text().length())
                : source.at(line).text()
        ).collect(Collectors.joining("\n"));
        return new CrossReferences(masked).all(this.boundaries()).stream().map(
            reference -> new Reference(
                reference.target(), Optional.of(reference.text()).map(String::strip).filter(text -> !text.isEmpty()),
                reference.local() && declared.contains(reference.identifier()),
                fragment.spanOf(reference.start(), reference.end())
            )
        ).toList();
    }
}
