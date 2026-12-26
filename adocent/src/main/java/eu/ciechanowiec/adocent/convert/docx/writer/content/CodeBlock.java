package eu.ciechanowiec.adocent.convert.docx.writer.content;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.LineBreak;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.look.RunLook;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * A block of code, written as one paragraph in the source code style.
 *
 * <p>The code is taken without the line ends that open and close it, and every other line end is a
 * line break of its own. Highlighted code is written as one run for each piece of a token on a line,
 * set in the character style of the token. A block that is not highlighted is written as one run for each
 * line, set in the verbatim character style. A line that holds nothing writes no run. The block is
 * not a paragraph of body text, so the paragraph after it opens a passage.
 *
 * @param code     the code, as the source holds it
 * @param language the language the code is written in, or nothing when the source names none
 */
public record CodeBlock(String code, Optional<String> language) implements Block {

    /**
     * The paragraph style a block of code is set in.
     */
    static final String STYLE = "SourceCode";

    private static final String LINE_END = "\n";

    private static final LineBreak BREAK = new LineBreak();

    private static final Pattern OPENING_AND_CLOSING = Pattern.compile("\\A\\n+|\\n+\\z");

    @Override
    public void written(Body body) {
        String text = this.trimmed();
        WrittenMarkup output = new WrittenMarkup();
        Runs runs = new Runs(body, RunLook.plain(), output);
        this.language().flatMap(name -> body.writing().highlighting().tokens(name, text)).ifPresentOrElse(
            tokens -> tokens.forEach(token -> lines(runs, token.style(), token.text())),
            () -> lines(runs, Code.STYLE, text)
        );
        String properties = String.join("", body.look().styled(STYLE).properties());
        body.element("<w:p><w:pPr>" + properties + "</w:pPr>" + output.joined() + "</w:p>");
        body.writing().passageOpened();
    }

    @Override
    public String text() {
        return this.trimmed();
    }

    private String trimmed() {
        return OPENING_AND_CLOSING.matcher(this.code()).replaceAll("");
    }

    /*
     * Text that runs over several lines is written as its pieces on each line, with a line break
     * between two lines, and a piece that holds nothing is not written.
     */
    private static void lines(Runs runs, String style, String text) {
        String[] pieces = text.split(LINE_END, -1);
        piece(runs, style, pieces[0]);
        Arrays.stream(pieces, 1, pieces.length).forEach(
            piece -> {
                BREAK.written(runs);
                piece(runs, style, piece);
            }
        );
    }

    private static void piece(Runs runs, String style, String piece) {
        if (!piece.isEmpty()) {
            runs.styled(style).text(piece);
        }
    }
}
