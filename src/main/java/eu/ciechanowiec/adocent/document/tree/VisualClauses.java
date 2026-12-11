package eu.ciechanowiec.adocent.document.tree;

import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.asciidoctor.ast.StructuralNode;

/**
 * Complete ordinary-prose clauses that explicitly identify or explain one adjacent visual.
 */
@UtilityClass
final class VisualClauses {

    private static final String WORDS = "[\\p{L}\\p{N}][\\p{L}\\p{N} ,'-]*";

    private static final Pattern FIGURE = Pattern.compile(
        "(?:The following figure shows |Poniższy rysunek przedstawia )" + WORDS + "\\."
    );

    private static final Pattern EXPLANATION = Pattern.compile(
        "(?:(?:This figure|This diagram|The figure|The diagram) shows " + WORDS
            + "|(?:Ten rysunek|Ten diagram|Rysunek|Diagram) przedstawia " + WORDS
            + "|Each arrow points from " + WORDS + " to " + WORDS
            + "|Każda strzałka prowadzi od " + WORDS + " do " + WORDS + ")\\."
    );

    private static final Pattern DECORATIVE = Pattern.compile(
        "(?:The following image is decorative|Poniższy obraz jest dekoracyjny)\\."
    );

    static boolean figure(StructuralNode node) {
        return FIGURE.matcher(prose(node)).matches();
    }

    static boolean explains(StructuralNode node) {
        return figure(node) || EXPLANATION.matcher(prose(node)).matches();
    }

    static boolean decorative(StructuralNode node) {
        return DECORATIVE.matcher(prose(node)).matches();
    }

    private static String prose(StructuralNode node) {
        return "paragraph".equals(node.getContext())
            ? String.join(" ", NodeTree.linesOf(node)).strip().replaceAll("[\\s\\p{Z}]+", " ") : "";
    }
}
