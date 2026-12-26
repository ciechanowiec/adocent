package eu.ciechanowiec.adocent.rule.markup.block;

import eu.ciechanowiec.adocent.facts.Block;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.BlockOrigin;
import java.util.List;
import java.util.stream.IntStream;

/**
 * The placement of a finding about one line of a source block's native content.
 *
 * <p>A finding is placed at the faulty content line when every native content line equals the expanded
 * source line at the block's native position, which also holds across an include inside the block. Any
 * other block, such as one whose content a conditional or an indentation option changed, places the
 * finding at its first content line.
 *
 * @param source the expanded source of the document
 * @param block  the block the finding is about
 * @param origin the native origin of that block
 */
record ContentPlacement(DocumentSource source, Block block, BlockOrigin origin) {

    private static final String FEED = "\n";

    private static final int FIRST = 1;

    /**
     * Places a finding about one content line.
     *
     * @param line the zero-based line of the native content
     * @return the span of that line when the content matches its source, otherwise the block's first line
     */
    SourceSpan at(int line) {
        int position = this.origin().position();
        List<String> lines = this.origin().content().map(read -> List.of(read.text().split(FEED, -1)))
            .orElse(List.of());
        boolean aligned = position + lines.size() - FIRST <= this.source().count()
            && IntStream.range(0, lines.size())
                .allMatch(index -> this.source().at(position + index).text().equals(lines.get(index)));
        SourceSpan span = this.block().span();
        return aligned ? this.source().spanIn(position + line, FIRST, FIRST)
            : new SourceSpan(span.path(), span.startLine(), FIRST, span.startLine(), FIRST);
    }
}
