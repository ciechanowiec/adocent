package eu.ciechanowiec.adocent.convert.docx.code;

import eu.ciechanowiec.adocent.convert.docx.numbering.NumberingLevels;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.experimental.UtilityClass;

/**
 * Genuine WordprocessingML blocks with editable runs, explicit breaks and measurable cells.
 */
@UtilityClass
public final class CodeBlockFixture {

    public static final String CHARACTER = "<w:rStyle w:val=\"VerbatimChar\" />";

    public static final String FONT = "<w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\" />";

    public static final String SIZE = "<w:sz w:val=\"22\" />";

    public static final String STYLES = "<w:styles><w:style w:styleId=\"VerbatimChar\"><w:rPr>"
        + FONT + SIZE + "</w:rPr></w:style></w:styles>";

    private static final String OPENING = "<w:document xmlns:w=\"http://schemas.openxmlformats.org/"
        + "wordprocessingml/2006/main\"><w:body>";

    private static final String STYLE = "<w:pStyle w:val=\"SourceCode\" />";

    private static final Pattern WRITTEN_SIZE = Pattern.compile("<w:sz w:val=\"(\\d+)\" />");

    public static String fit(String xml) {
        return new FittedCodeBlocks(NumberingLevels.in(""), new CodeStyles(STYLES)).applied(xml);
    }

    public static String document(String body) {
        return OPENING + body + "</w:body></w:document>";
    }

    public static String paragraph(String text, String properties) {
        String[] lines = text.split("\n", -1);
        return "<w:p><w:pPr>" + STYLE + properties + "</w:pPr>"
            + IntStream.range(0, lines.length).mapToObj(index -> run(lines[index], index < lines.length - 1))
                .collect(Collectors.joining()) + "</w:p>";
    }

    static String run(String text, boolean followed) {
        return "<w:r><w:rPr>" + CHARACTER + "</w:rPr><w:t xml:space=\"preserve\">" + text + "</w:t>"
            + (followed ? "<w:br />" : "") + "</w:r>";
    }

    public static String table(String body, String properties) {
        return "<w:tbl><w:tblPr>" + properties + "</w:tblPr><w:tr>" + body + "</w:tr></w:tbl>";
    }

    public static String cell(String body, String width, String margins) {
        return "<w:tc><w:tcPr><w:tcW w:w=\"" + width + "\" w:type=\"dxa\" />" + margins
            + "</w:tcPr>" + body + "</w:tc>";
    }

    public static List<String> sizes(String xml) {
        return WRITTEN_SIZE.matcher(xml).results().map(size -> size.group(1)).toList();
    }
}
