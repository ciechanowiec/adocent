package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.facts.BodyParagraph;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ProseBody;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Numbered prose within one native body, with standalone block boundaries intact.
 *
 * @param body    direct blocks after non-prose wording and genuine fragments have been excluded
 * @param wording the citation-aware wording of the document
 */
record BodyNumbering(ProseBody body, ListWording wording) {

    private static final int SEVERAL = 2;

    /**
     * Reports plain paragraphs and later separate numbered-prose groups.
     *
     * @return findings at the original paragraph locations
     */
    Stream<Finding> findings() {
        return Stream.concat(this.plain(), this.split());
    }

    private Stream<Finding> plain() {
        List<BodyParagraph> paragraphs = this.body().paragraphs();
        return IntStream.range(0, paragraphs.size()).filter(_ -> paragraphs.size() >= SEVERAL)
            .filter(index -> paragraphs.get(index).paragraph().listItem().isEmpty())
            .filter(index -> !this.introduction(paragraphs, index))
            .mapToObj(
                index -> Finding.at(
                    paragraphs.get(index).paragraph(),
                    ("Plain paragraph in a section body of %d paragraphs, where only one period-ended opening "
                        + "paragraph immediately followed by numbered paragraphs may remain plain; "
                        + "number a paragraph introducing a standalone block and attach the block with '+'")
                        .formatted(paragraphs.size())
                )
            );
    }

    private Stream<Finding> split() {
        return this.body().blocks().stream().filter(block -> "olist".equals(block.kind()))
            .flatMap(block -> block.paragraphs().stream().findFirst().stream()).skip(1)
            .map(
                opening -> Finding.at(
                    opening.paragraph(),
                    "Numbered prose starts a separate list in the same section body; if a blank line before a '//' "
                        + "line comment caused the split, remove that blank line to continue the list; otherwise "
                        + "attach intervening content to its owning numbered paragraph with '+' "
                        + "or begin a separate section"
                )
            );
    }

    private boolean introduction(List<BodyParagraph> paragraphs, int index) {
        return index == 0 && this.wording().of(paragraphs.getFirst().paragraph()).strip().endsWith(".")
            && paragraphs.stream().skip(1).allMatch(owned -> owned.paragraph().listItem().isPresent())
            && this.adjacent(paragraphs.getFirst());
    }

    private boolean adjacent(BodyParagraph opening) {
        return this.body().blocks().stream().dropWhile(block -> !block.paragraphs().contains(opening))
            .skip(1).findFirst().filter(block -> "olist".equals(block.kind()))
            .filter(block -> !block.paragraphs().isEmpty()).isPresent();
    }
}
