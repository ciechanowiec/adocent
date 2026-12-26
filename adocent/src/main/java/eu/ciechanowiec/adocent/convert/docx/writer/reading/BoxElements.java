package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.experimental.UtilityClass;

/**
 * The readings of the DocBook elements the conversion draws in boxes: admonitions, sidebars and
 * examples.
 *
 * <p>An admonition, a sidebar and an example are read as their title, a paragraph without paragraph
 * semantics, followed by what they hold, kept together under their identifier. Nothing else is
 * written for the box itself, neither the kind of the admonition nor a frame, because the conversion
 * draws the box between the markers it puts around the element. An informal example is read as what
 * it holds, kept together without its title or its identifier, so that a list item it opens does not
 * open with a list. None of them is a paragraph or opens a passage, so
 * the paragraphs inside and after them are body text as they would be without them.
 */
@UtilityClass
final class BoxElements {

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement boxed = (element, reading) -> List.of(Titles.titled(element, reading, reading.blocks(element)));
        return Map.ofEntries(
            Map.entry("note", boxed),
            Map.entry("tip", boxed),
            Map.entry("important", boxed),
            Map.entry("warning", boxed),
            Map.entry("caution", boxed),
            Map.entry("sidebar", boxed),
            Map.entry("example", boxed),
            Map.entry(
                "informalexample", (element, reading) -> List.of(
                    new Division(Optional.empty(), reading.blocks(element))
                )
            )
        );
    }
}
