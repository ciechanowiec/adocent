package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A list of terms, each followed by its definition.
 *
 * <p>The terms of an entry are one paragraph in the definition term style, and the blocks of its
 * definition are set in the definition style, a block that sets a style of its own among them
 * keeping it. The list is not a paragraph, so it opens a passage and the paragraph after it is a
 * first paragraph.
 *
 * @param entries the entries of the list
 */
public record DefinitionList(List<DefinitionEntry> entries) implements Block {

    private static final String TERM = "DefinitionTerm";

    private static final String DEFINITION = "Definition";

    /**
     * Copies the entries so that the list holds what it was given and nothing reaches them after.
     */
    public DefinitionList {
        entries = List.copyOf(entries);
    }

    @Override
    public void written(Body body) {
        this.entries().forEach(
            entry -> {
                new Paragraph(entry.term(), false).written(body.styled(TERM));
                body.styled(DEFINITION).written(entry.definition());
            }
        );
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return this.entries().stream().map(DefinitionEntry::text).collect(Collectors.joining());
    }
}
