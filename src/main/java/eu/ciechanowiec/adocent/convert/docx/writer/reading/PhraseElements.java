package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Formatted;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Code;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Group;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Quote;
import eu.ciechanowiec.adocent.convert.docx.writer.content.QuoteMark;
import eu.ciechanowiec.adocent.convert.docx.writer.look.Formatting;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import java.util.Arrays;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that set a phrase of running text apart.
 *
 * <p>An emphasis is formatted by its role. A piece of code is read as the whole text it holds, whatever is
 * nested in it, with every stretch of space characters taken for one space and none at its ends. A
 * phrase with a role or an identifier is kept together as a group, and a phrase without either is
 * read as the text it holds. A quotation takes double marks, and single marks inside another.
 */
@UtilityClass
final class PhraseElements {

    private static final Pattern SPACES = Pattern.compile("[\\t\\n\\x0B\\f\\r\\p{Zs}]+");

    private static final String ROLE = "role";

    /**
     * Gives the readings of the family.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.ofEntries(
            Map.entry(
                "emphasis", (element, reading) -> formatted(
                    Formatting.emphasized(Nodes.attribute(element, ROLE)), element, reading
                )
            ),
            Map.entry("superscript", (element, reading) -> formatted(Formatting.SUPERSCRIPT, element, reading)),
            Map.entry("subscript", (element, reading) -> formatted(Formatting.SUBSCRIPT, element, reading)),
            Map.entry("literal", (element, _) -> Inlines.of(new Code(code(element.getTextContent())))),
            Map.entry("phrase", PhraseElements::phrase),
            Map.entry("quote", PhraseElements::quote)
        );
    }

    private static Inlines formatted(Formatting formatting, Element element, Reading reading) {
        return Inlines.of(new Formatted(formatting, reading.inlines(element)));
    }

    private static String code(String text) {
        return Arrays.stream(SPACES.split(text)).filter(word -> !word.isEmpty()).collect(Collectors.joining(" "));
    }

    private static Inlines phrase(Element element, Reading reading) {
        Inlines content = reading.inlines(element);
        boolean grouped = Nodes.attribute(element, ROLE).isPresent() || Nodes.identity(element).isPresent();
        return grouped ? Inlines.of(new Group(Nodes.identity(element), content)) : content;
    }

    private static Inlines quote(Element element, Reading reading) {
        return Inlines.of(new Quote(QuoteMark.nested(reading.quotes()), reading.quoted().inlines(element)));
    }
}
