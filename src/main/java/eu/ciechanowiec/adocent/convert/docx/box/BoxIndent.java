package eu.ciechanowiec.adocent.convert.docx.box;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Paragraph indentation made relative to the box that now supplies the outer offset.
 *
 * <p>Only paragraphs directly inside the box move. Paragraphs in existing table cells retain
 * their own coordinate system, and deeper lists keep the indentation beyond the parent column.
 * The original XML, including text and run formatting, is otherwise preserved.
 *
 * @param left the indentation already supplied by the enclosing box
 */
record BoxIndent(int left) implements PartTransform {

    private static final String TABLE_START = "<w:tbl";

    private static final String TABLE_END = "</w:tbl>";

    private static final Pattern BLOCKS = Pattern.compile(
        "(?U)<w:tbl\\b[^>]*>|</w:tbl>|" + WordTable.paragraphs().pattern(), Pattern.DOTALL
    );

    private static final XmlRewrite LEFT = new XmlRewrite("(?U)(<w:ind\\b[^>]*\\bw:left=\")(\\d+)(\")");

    private static final XmlRewrite TABS = new XmlRewrite("(?U)(<w:tab\\b[^>]*\\bw:pos=\")(\\d+)(\")");

    @Override
    public String applied(String xml) {
        if (this.left() == 0) {
            return xml;
        }
        StringBuilder written = new StringBuilder(xml.length());
        Matcher blocks = BLOCKS.matcher(xml);
        int depth = 0;
        while (blocks.find()) {
            String block = blocks.group();
            depth = nesting(block, depth);
            String replacement = depth == 0 ? this.shifted(block) : block;
            blocks.appendReplacement(written, Matcher.quoteReplacement(replacement));
        }
        blocks.appendTail(written);
        return written.toString();
    }

    private static int nesting(String block, int depth) {
        if (block.startsWith(TABLE_START)) {
            return depth + 1;
        }
        return TABLE_END.equals(block) ? depth - 1 : depth;
    }

    private String shifted(String paragraph) {
        return this.shifted(TABS, this.shifted(LEFT, paragraph));
    }

    private String shifted(XmlRewrite shape, String paragraph) {
        return shape.in(
            paragraph,
            value -> value.group(1) + Math.max(0, Integer.parseInt(value.group(2)) - this.left()) + value.group(3)
        );
    }
}
