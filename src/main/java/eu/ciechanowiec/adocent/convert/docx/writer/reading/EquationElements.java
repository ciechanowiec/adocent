package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Code;
import eu.ciechanowiec.adocent.convert.docx.writer.content.CodeBlock;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Division;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Element;

/**
 * The readings of the DocBook elements that hold an equation.
 *
 * <p>An equation is written as its source, the text of its math phrase, set as code rather than as
 * typeset math, which is how the PDF of a document shows it too. An equation standing on its own is a
 * block of code that names no language, kept under its identifier, and the title of a formal equation
 * is not written. An equation in running text is a piece of code. An equation that holds no math
 * phrase, such as one the source wrote in AsciiMath and the renderer turned into MathML, carries no
 * source to write and stops the conversion.
 */
@UtilityClass
final class EquationElements {

    private static final Pattern SPACES = Pattern.compile("[\\t\\n\\x0B\\f\\r\\p{Zs}]+");

    /**
     * Gives the readings of the family that stand between blocks.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, BlockElement> blocks() {
        BlockElement equation = (element, _) -> List.of(
            new Division(
                Nodes.identity(element), List.of(new CodeBlock(source(element), Optional.empty()))
            )
        );
        return Map.ofEntries(Map.entry("informalequation", equation), Map.entry("equation", equation));
    }

    /**
     * Gives the readings of the family that stand in running text.
     *
     * @return the readings, under the local names of their elements
     */
    static Map<String, InlineElement> inlines() {
        return Map.of("inlineequation", (element, _) -> Inlines.of(new Code(collapsed(source(element)))));
    }

    private static String source(Element element) {
        return Nodes.child(element, "mathphrase").map(Element::getTextContent).orElseThrow(
            () -> new FailedRunException(
                "The DOCX writer cannot convert the DocBook <%s> that holds no <mathphrase>, such as one written"
                    .formatted(element.getLocalName()) + " in AsciiMath, which the renderer writes as MathML"
            )
        );
    }

    /*
     * An equation in running text is set the way a piece of code in running text is: every stretch of
     * space characters is one space, and there is none at its ends.
     */
    private static String collapsed(String source) {
        return Arrays.stream(SPACES.split(source)).filter(word -> !word.isEmpty()).collect(Collectors.joining(" "));
    }
}
