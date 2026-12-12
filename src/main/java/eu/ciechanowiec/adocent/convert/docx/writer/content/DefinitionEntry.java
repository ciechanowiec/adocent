package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import java.util.List;
import java.util.stream.Collectors;

/**
 * One entry of a list of definitions: the terms it defines and the blocks that define them.
 *
 * @param term       the terms, as one piece of running text
 * @param definition the blocks of the definition, none when the entry defines nothing
 */
public record DefinitionEntry(Inlines term, List<Block> definition) {

    /**
     * Copies the blocks so that the entry holds what it was given and nothing reaches them after.
     */
    public DefinitionEntry {
        definition = List.copyOf(definition);
    }

    /**
     * Gives the entry as plain text.
     *
     * @return the text of its terms and its definition, without any formatting
     */
    String text() {
        return this.term().text() + this.definition().stream().map(Block::text).collect(Collectors.joining());
    }
}
