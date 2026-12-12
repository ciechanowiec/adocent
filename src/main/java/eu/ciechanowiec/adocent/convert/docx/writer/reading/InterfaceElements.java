package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Group;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that name parts of a user interface: keys, buttons and menus.
 *
 * <p>A single key, a button or a menu item is read as the text it holds. A combination of keys is
 * kept together as the keys joined by plus signs, and a menu choice as the menu items joined by
 * arrows, each read as the text it holds directly.
 */
@UtilityClass
final class InterfaceElements {

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        InlineElement named = (element, reading) -> reading.inlines(element);
        return Map.ofEntries(
            Map.entry("keycap", named),
            Map.entry("guibutton", named),
            Map.entry("guimenu", named),
            Map.entry("guisubmenu", named),
            Map.entry("guimenuitem", named),
            Map.entry("keycombo", (element, _) -> joined(element, "+")),
            Map.entry("menuchoice", (element, _) -> joined(element, " > "))
        );
    }

    private static Inlines joined(Element element, String separator) {
        String text = Nodes.elements(element).stream().map(Nodes::ownText).collect(Collectors.joining(separator));
        return Inlines.of(new Group(Optional.empty(), TextTokens.of(text)));
    }
}
