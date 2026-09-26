package eu.ciechanowiec.adocent.facts;

import java.util.List;
import java.util.Optional;

/**
 * One section of the document, named by its heading.
 *
 * <p>The anchor is the anchor an author wrote above or beside the heading. A section that carries no
 * written anchor carries none here either, because an identifier the parser invented for it stands
 * nowhere in the sources and a finding could not point at it.
 *
 * <p>A heading is not a sentence of {@link Document#sentences()}. Its author wording and its words are
 * read from the title, a sentence placed as {@link Placement#HEADING}.
 *
 * @param heading     the heading as written, markup included, after attribute references have been
 *                    filled in
 * @param title       the heading read as one sentence of author wording, with its words
 * @param level       the one-based level of the heading, where a part title is level one
 * @param anchor      the anchor written for the section, when one is written
 * @param subsections the sections nested directly inside this one, in the order they are written
 * @param body        the paragraphs written directly in this section, in the order they are written
 * @param span        the place in the sources the heading was written at
 */
public record Section(
    String heading,
    Sentence title,
    int level,
    Optional<Anchor> anchor,
    List<Section> subsections,
    List<Paragraph> body,
    SourceSpan span
) implements DocumentElement {

    /**
     * Copies both lists so that the section stays the section it was read as.
     */
    public Section {
        subsections = List.copyOf(subsections);
        body = List.copyOf(body);
    }

    @Override
    public List<Section> subsections() {
        return List.copyOf(this.subsections);
    }

    @Override
    public List<Paragraph> body() {
        return List.copyOf(this.body);
    }
}
