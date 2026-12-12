package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import eu.ciechanowiec.adocent.convert.docx.wordml.CodeBlockArea;
import eu.ciechanowiec.adocent.convert.docx.wordml.ParagraphProperties;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordTable;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Wide ASCII code paragraphs, uniformly reduced while retaining editable text and line breaks.
 *
 * <p>The XML tree is used only to measure decoded text and containing cells. The original XML is
 * patched at run properties alone so fitting cannot rewrite text, bookmarks, or highlighting.
 *
 * @param levels the corrected numbering indentation
 * @param styles the font declarations of the reference document
 */
public record FittedCodeBlocks(NumberingLevels levels, CodeStyles styles) implements PartTransform {

    private static final XmlRewrite PARAGRAPHS = new XmlRewrite(WordTable.paragraphs().pattern());

    private static final XmlRewrite RUNS = new XmlRewrite(WordRun.runs().pattern());

    private static final Pattern SOURCE = Pattern.compile("(?U)<w:pStyle\\b[^>]*w:val=\"SourceCode\"");

    private static final Pattern RIGHT = Pattern.compile("(?U)<w:ind\\b[^>]*w:right=\"(\\d+)\"");

    private static final Pattern SIZES = Pattern.compile("(?U)<w:sz(?:Cs)?\\b[^>]*/>");

    private static final Pattern PROPERTIES = Pattern.compile("<w:rPr(?:\\s[^>]*)?>.*?</w:rPr>", Pattern.DOTALL);

    private static final Pattern EMPTY_PROPERTIES = Pattern.compile("<w:rPr\\s*/>");

    private static final int ASCII_FIRST = 32;

    private static final int ASCII_LAST = 126;

    private static final int MULTILINE_PERCENT = 55;

    private static final int SINGLELINE_PERCENT = 85;

    private static final int PERCENT = 100;

    @Override
    public String applied(String xml) {
        if (!SOURCE.matcher(xml).find()) {
            return xml;
        }
        Iterator<CodeBlockArea> areas = CodeBlockArea.in(xml).iterator();
        return PARAGRAPHS.in(xml, paragraph -> this.fitted(paragraph.group(), areas.next()));
    }

    private String fitted(String paragraph, CodeBlockArea area) {
        String text = area.text();
        boolean source = SOURCE.matcher(ParagraphProperties.in(paragraph).orElse("")).find();
        if (!source || !text.codePoints().allMatch(FittedCodeBlocks::measurable)) {
            return paragraph;
        }
        int right = RIGHT.matcher(ParagraphProperties.in(paragraph).orElse("")).results().findFirst()
            .map(value -> Integer.valueOf(value.group(1))).orElse(0);
        int width = area.width() - this.levels().indentOf(paragraph) - right;
        return this.resized(paragraph, text.lines().toList(), width);
    }

    private String resized(String paragraph, List<String> lines, int width) {
        int columns = lines.stream().mapToInt(String::length).max().orElse(0);
        Optional<CodeFont> font = this.styles().font(paragraph);
        if (columns == 0 || width <= 0 || font.isEmpty()) {
            return paragraph;
        }
        CodeFont original = font.orElseThrow();
        int fitted = original.fitted(width, columns);
        int minimum = minimum(lines.size());
        return fitted >= original.halfPoints() || fitted * PERCENT < original.halfPoints() * minimum
            ? paragraph : RUNS.in(paragraph, run -> sized(run.group(), fitted));
    }

    private static int minimum(int lines) {
        return lines > 1 ? MULTILINE_PERCENT : SINGLELINE_PERCENT;
    }

    private static boolean measurable(int character) {
        boolean printable = character >= ASCII_FIRST && character <= ASCII_LAST;
        return character == '\n' || character == '\r' || printable;
    }

    private static String sized(String run, int size) {
        String values = "<w:sz w:val=\"" + size + "\" /><w:szCs w:val=\"" + size + "\" />";
        Matcher properties = PROPERTIES.matcher(run);
        if (properties.find()) {
            String kept = SIZES.matcher(properties.group()).replaceAll("");
            return XmlRewrite.once(run, properties.group(), kept.replace("</w:rPr>", values + "</w:rPr>"));
        }
        String written = "<w:rPr>" + values + "</w:rPr>";
        Matcher empty = EMPTY_PROPERTIES.matcher(run);
        return empty.find() ? XmlRewrite.once(run, empty.group(), written)
            : run.substring(0, run.indexOf('>') + 1) + written + run.substring(run.indexOf('>') + 1);
    }
}
