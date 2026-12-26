package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every DocBook element the writer reads, under its local name.
 *
 * <p>This is the one place the readings are registered. Each family of elements keeps its readings
 * in a class of its own and is joined in here with one line. A name is read one way only, so two
 * families registering the same name is an error of the build rather than a choice made at random.
 *
 * @param blocks  the readings of the elements that stand between blocks
 * @param inlines the readings of the elements that stand in running text
 */
public record Vocabulary(Map<String, BlockElement> blocks, Map<String, InlineElement> inlines) {

    /**
     * Copies the readings so that the vocabulary holds what it was given and nothing reaches them after.
     */
    public Vocabulary {
        blocks = Map.copyOf(blocks);
        inlines = Map.copyOf(inlines);
    }

    /**
     * Gives the readings of every DocBook element the writer supports.
     *
     * @return the vocabulary of DocBook
     */
    public static Vocabulary docbook() {
        return new Vocabulary(
            joined(
                List.of(
                    SectionElements.blocks(), ProseElements.blocks(), TableElements.blocks(), ListElements.blocks(),
                    DefinitionElements.blocks(), QuotationElements.blocks(), BoxElements.blocks(),
                    BibliographyElements.blocks(), HtmlElements.blocks(), CodeElements.blocks(),
                    EquationElements.blocks(), PictureElements.blocks()
                )
            ),
            joined(
                List.of(
                    PhraseElements.inlines(), ReferenceElements.inlines(), InterfaceElements.inlines(),
                    QuotationElements.inlines(), BibliographyElements.inlines(), HtmlElements.inlines(),
                    EquationElements.inlines(), PictureElements.inlines()
                )
            )
        );
    }

    /**
     * Finds the reading of an element that stands between blocks.
     *
     * @param name the local name of the element
     * @return the reading, or nothing when the element does not stand between blocks
     */
    Optional<BlockElement> block(String name) {
        return Optional.ofNullable(this.blocks().get(name));
    }

    /**
     * Finds the reading of an element that stands in running text.
     *
     * @param name the local name of the element
     * @return the reading, or nothing when the element does not stand in running text
     */
    Optional<InlineElement> inline(String name) {
        return Optional.ofNullable(this.inlines().get(name));
    }

    /**
     * Joins the readings of several families into one, refusing a name registered twice.
     *
     * @param <T>      the kind of reading
     * @param families the readings of each family
     * @return the readings of every family
     */
    static <T> Map<String, T> joined(List<Map<String, T>> families) {
        Map<String, T> joined = new HashMap<>();
        families.forEach(family -> family.forEach((name, reading) -> registered(joined, name, reading)));
        return joined;
    }

    private static <T> void registered(Map<String, T> joined, String name, T reading) {
        if (joined.containsKey(name)) {
            throw new FailedRunException("Two DocBook readings are registered for the element <%s>".formatted(name));
        }
        joined.put(name, reading);
    }
}
