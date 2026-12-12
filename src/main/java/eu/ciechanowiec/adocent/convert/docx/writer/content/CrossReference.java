package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * The text a cross reference stands for, read off its target.
 *
 * <p>A target carrying a reference label is referred to by its label. A part, a chapter, a section,
 * a table or a figure is referred to by the text its title holds directly, without the text of
 * anything nested in the title, and without the title being trimmed. Any other target is referred
 * to by the name of its element followed by an underscore and the word title. A target missing
 * from the document, or titled element without a title, is referred to by three question marks.
 */
@UtilityClass
public final class CrossReference {

    private static final Set<String> TITLED = Set.of(
        "part", "chapter", "section", "sect1", "sect2", "sect3", "sect4", "sect5", "table", "figure"
    );

    private static final String MISSING = "???";

    /**
     * Reads the text a cross reference stands for.
     *
     * @param target the element referred to, or nothing when the document holds none of that identifier
     * @return the text of the reference
     */
    public static Inlines text(Optional<Element> target) {
        return TextTokens.of(target.map(CrossReference::label).orElse(MISSING));
    }

    private static String label(Element target) {
        return Nodes.attribute(target, "xreflabel").orElseGet(() -> titled(target));
    }

    private static String titled(Element target) {
        return TITLED.contains(target.getLocalName()) ? title(target) : target.getLocalName() + "_title";
    }

    private static String title(Element target) {
        NodeList titles = target.getElementsByTagNameNS("*", "title");
        return titles.getLength() == 0 ? MISSING : Nodes.ownText((Element) titles.item(0));
    }
}
