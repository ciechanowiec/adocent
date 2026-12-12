package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Formatted;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Paragraph;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Space;
import eu.ciechanowiec.adocent.convert.docx.writer.content.DefinitionEntry;
import eu.ciechanowiec.adocent.convert.docx.writer.content.DefinitionList;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements of lists of definitions, of glossaries, and of questions and
 * answers.
 *
 * <p>The terms an entry defines are read as one piece of running text, each trimmed, joined by a
 * semicolon and a space. A list of definitions carries neither its title nor its identifier, and
 * neither does an entry. A set of questions and answers is read as the blocks of its questions and
 * answers, one after another, a question opening with a strong Q and a colon and an answer with a
 * strong A and a colon where it opens with a paragraph. A set carries neither its title nor its
 * identifier. An entry of a glossary stands on its own, with no list around it, and is read the way
 * Pandoc reads it: each term a plain paragraph of its own, trimmed, and a term that holds nothing no
 * paragraph at all, followed by the blocks of the definition, so an entry is no list of definitions.
 */
@UtilityClass
final class DefinitionElements {

    private static final String TERM = "term";

    private static final String QUESTION = "question";

    private static final String GLOSSARY_TERM = "glossterm";

    private static final Inlines SEPARATOR = new Inlines(List.of(new Characters(";"), new Space()));

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        return Map.ofEntries(
            Map.entry("variablelist", DefinitionElements::definitions),
            Map.entry("qandaset", DefinitionElements::questions),
            Map.entry("glossentry", DefinitionElements::glossary)
        );
    }

    private static List<Block> definitions(Element element, Reading reading) {
        List<DefinitionEntry> entries = Members.of(element, Set.of("varlistentry")).stream()
            .map(entry -> entry(entry, reading)).toList();
        return List.of(new DefinitionList(entries));
    }

    private static DefinitionEntry entry(Element entry, Reading reading) {
        Inlines term = Inlines.empty();
        List<Block> definition = new ArrayList<>();
        for (Element member : Members.of(entry, Set.of(TERM, "listitem"))) {
            term = read(member, reading, term, definition);
        }
        return new DefinitionEntry(term, definition);
    }

    /*
     * Reads one member of an entry in its turn: a term is joined to the terms read before it, and a
     * definition adds its blocks to the definition.
     */
    private static Inlines read(Element member, Reading reading, Inlines term, List<Block> definition) {
        if (!TERM.equals(member.getLocalName())) {
            definition.addAll(reading.blocks(member));
            return term;
        }
        Inlines read = reading.inlines(member).trimmed();
        return term.isEmpty() ? read : term.plus(SEPARATOR).plus(read);
    }

    private static List<Block> glossary(Element entry, Reading reading) {
        return Members.of(entry, Set.of(GLOSSARY_TERM, "glossdef")).stream()
            .flatMap(member -> glossed(member, reading).stream()).toList();
    }

    private static List<Block> glossed(Element member, Reading reading) {
        if (!GLOSSARY_TERM.equals(member.getLocalName())) {
            return reading.blocks(member);
        }
        Inlines term = reading.inlines(member).trimmed();
        return term.isEmpty() ? List.of() : List.of(new Paragraph(term, true));
    }

    private static List<Block> questions(Element element, Reading reading) {
        return Members.of(element, Set.of("qandaentry")).stream()
            .flatMap(entry -> Members.of(entry, Set.of(QUESTION, "answer")).stream())
            .flatMap(member -> labelled(member, reading).stream()).toList();
    }

    private static List<Block> labelled(Element member, Reading reading) {
        List<Block> blocks = new ArrayList<>(reading.blocks(member));
        if (!blocks.isEmpty() && blocks.getFirst() instanceof Paragraph paragraph) {
            String label = QUESTION.equals(member.getLocalName()) ? "Q:" : "A:";
            Inlines opening = new Inlines(
                List.of(new Formatted(Formatting.STRONG, TextTokens.of(label)), new Characters(Space.TEXT))
            );
            blocks.set(0, paragraph.opened(opening));
        }
        return blocks;
    }
}
