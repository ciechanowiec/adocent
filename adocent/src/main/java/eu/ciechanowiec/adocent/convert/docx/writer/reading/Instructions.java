package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import java.util.Optional;
import java.util.Set;
import lombok.experimental.UtilityClass;
import org.w3c.dom.Node;
import org.w3c.dom.ProcessingInstruction;
import org.w3c.dom.Text;

/**
 * The processing instructions the renderer leaves in DocBook, and what each of them stands for.
 *
 * <p>The line break is the one instruction that stands for something in the document. The others
 * mark the table of contents, section numbering, thematic breaks and page breaks, which the
 * conversion writes by other means, or hint at how a DocBook stylesheet lays out a table, which a
 * word processor decides for itself, so they are passed over. The one hint the writer does read, the
 * width of a table, the table reads for itself. Any other instruction is one the writer does not know.
 */
@UtilityClass
public final class Instructions {

    private static final String BREAK = "asciidoc-br";

    private static final Set<String> PASSED = Set.of(
        "asciidoc-toc", "asciidoc-numbered", "asciidoc-hr", "asciidoc-pagebreak", "dbfo", "dbhtml"
    );

    /**
     * Tells whether an instruction is a line break.
     *
     * @param instruction the instruction
     * @return whether it breaks the line
     */
    static boolean broken(ProcessingInstruction instruction) {
        return BREAK.equals(instruction.getTarget());
    }

    /**
     * Tells whether an instruction marks something the conversion writes by other means.
     *
     * @param instruction the instruction
     * @return whether it is passed over
     */
    static boolean passed(ProcessingInstruction instruction) {
        return PASSED.contains(instruction.getTarget());
    }

    /**
     * Describes a node an error names.
     *
     * @param node the node
     * @return what the node is, as a reader of the error recognizes it
     */
    public static String described(Node node) {
        return instruction(node).or(() -> text(node)).orElseGet(() -> "node %s".formatted(node.getNodeName()));
    }

    private static Optional<String> instruction(Node node) {
        return node instanceof ProcessingInstruction instruction
            ? Optional.of("processing instruction <?%s?>".formatted(instruction.getTarget())) : Optional.empty();
    }

    private static Optional<String> text(Node node) {
        return node instanceof Text text ? Optional.of("text \"%s\"".formatted(text.getData().strip())) : Optional
            .empty();
    }
}
