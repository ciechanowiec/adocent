package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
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
        return this.parsed().facts().diagrams().stream().map(this::drawn).toList();
    }

    private DiagramBlock drawn(Block block) {
        int first = this.parsed().facts().origin(block).orElseThrow().position();
        DocumentSource source = this.parsed().document().source();
        return new DiagramBlock(
            IntStream.range(0, block.lines().size()).mapToObj(offset -> source.at(first + offset))
                .map(DiagramLine::of).toList()
        );
    }
}
