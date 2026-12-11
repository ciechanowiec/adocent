package eu.ciechanowiec.adocent.document.inline;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Native extent guards shared by model reference discovery and every markup target check.
 */
public final class ReferenceBoundaries {

    private final String text;

    private final List<Extent> extents;

    /**
     * Retains native ranges in the same expanded offset space as the source reference reader.
     *
     * @param source     the expanded source text
     * @param paragraphs known full native paragraph, item and cell extents
     */
    public ReferenceBoundaries(DocumentSource source, List<BodyParagraph> paragraphs) {
        this.text = source.text();
        this.extents = paragraphs.stream().map(
            paragraph -> new Extent(
                offset(source, paragraph.position(), paragraph.paragraph().span().startColumn()),
                offset(source, paragraph.position() + paragraph.lineCount() - 1, paragraph.lastColumn() + 1)
            )
        ).toList();
    }

    /**
     * Requires complete native containment when an opening has a known owner.
     *
     * @param reference an occurrence in the original expanded text
     * @return whether it stays within its owner, or is one line in an unassessed context
     */
    public boolean allows(CrossReference reference) {
        List<Extent> owners = this.extents.stream().filter(extent -> extent.contains(reference.start())).toList();
        return owners.isEmpty() ? !this.text.substring(reference.start(), reference.end()).contains("\n")
            : owners.stream().anyMatch(extent -> reference.end() <= extent.last());
    }

    /**
     * Matches code separately within each native owner, retaining one-line fallback for unassessed text.
     *
     * <p>Matching before checking containment could consume an opening delimiter from another owner.
     * Native ranges therefore replace the line fallback with their own independently assessed wording.
     *
     * @param written source text with protected markup gaps already hidden, at unchanged offsets
     * @return code-masked text in the original expanded offset space
     */
    String codeMasked(String written) {
        StringBuilder masked = new StringBuilder(
            Arrays.stream(written.split("\n", -1)).map(line -> new ReferenceCode(line).masked())
                .collect(Collectors.joining("\n"))
        );
        this.extents.forEach(
            extent -> masked.replace(
                extent.first(), extent.last(),
                new ReferenceCode(written.substring(extent.first(), extent.last())).masked()
            )
        );
        return masked.toString();
    }

    private static int offset(DocumentSource source, int line, int column) {
        return source.lines().stream().limit(line - 1L).mapToInt(written -> written.text().length() + 1).sum() + column
            - 1;
    }

    private record Extent(int first, int last) {

        private boolean contains(int offset) {
            return this.first() <= offset && offset < this.last();
        }
    }
}
