package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import eu.ciechanowiec.adocent.facts.parse.NativeContent;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Every drawing of one document.
 *
 * <p>Assessed native content supplies drawing identity independently of literal or listing syntax.
 * Expanded occurrence positions retain repeated includes and content spanning physical files.
 * Original source lines keep the tabs and trailing whitespace that rendering can hide.
 *
 * @param parsed the document to read the drawings of
 */
record Diagrams(ParsedDocument parsed) {

    /**
     * Gives every drawing of the document.
     *
     * @return the drawings, in the order they are written
     */
    List<DiagramBlock> all() {
        return this.parsed().facts().blocks().stream().filter(block -> block.origin().diagram())
            .map(this::drawn).toList();
    }

    private DiagramBlock drawn(NativeBlock block) {
        int first = block.origin().position();
        DocumentSource source = this.parsed().document().source();
        return new DiagramBlock(
            IntStream.range(0, block.block().lines().size()).mapToObj(offset -> source.at(first + offset))
                .map(DiagramLine::of).toList(),
            block.origin().content().flatMap(NativeContent::textLanguage)
                .orElse(this.parsed().document().language())
        );
    }
}
