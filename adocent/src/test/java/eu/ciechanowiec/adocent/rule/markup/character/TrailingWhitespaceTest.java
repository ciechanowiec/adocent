package eu.ciechanowiec.adocent.rule.markup.character;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.MarkupCharacterMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * How a space or a tab ending a source line is reported, and where it is left alone.
 *
 * <p>Every scenario runs in English and in Polish with native wording, since the rule applies to both
 * languages alike. The documents are written as ordinary string literals rather than text blocks,
 * because a text block strips the very whitespace the rule is about. Where a scenario reads many
 * lines, each line is declared as reported or kept beside its text, so the expected findings are
 * stated line by line rather than counted out.
 */
class TrailingWhitespaceTest {

    /*
     * The title line and the blank line LanguageText writes above every body, so a body line numbered
     * from one stands this many lines further down the document.
     */
    private static final int ABOVE = 2;

    private static final String CHAPTER = "chapter.adoc";

    private static final String SPACE = " ";

    private static final String TAB = "\t";

    private static final String LISTING = "----";

    private static final String LITERAL = "....";

    private static final String TABLE = "|===";

    private static final String CODE = "pool.acquire()";

    private static final String NOTHING = "";

    private static final String NEWLINE = "\n";

    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsAMixedRunOnceFromItsFirstCharacterToItsLast(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        String run = SPACE + TAB + SPACE;
        List<Finding> found = checked(root, language, sentence + run);
        assertEquals(1, found.size(), found.toString());
        Finding finding = found.getFirst();
        int line = ABOVE + 1;
        assertEquals(
            new SourceSpan(finding.span().path(), line, sentence.length() + 1, line, sentence.length() + run.length()),
            finding.span()
        );
        assertEquals(Optional.of(NOTHING), finding.replacement());
        assertEquals(
            WordingCatalog.carried().formatted(MarkupCharacterMessage.TRAILING_WHITESPACE, language, run.length()),
            finding.message()
        );
    }

    /*
     * Notation is read like prose: a heading, a list item, a table cell, an attribute entry, a block
     * attribute line, a comment, a line of a comment block or a passthrough block, a line of nothing
     * but whitespace, and the delimiters of a listing, a fenced block and a literal block. The content
     * of the blocks those delimiters open is kept, whitespace or none.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void reportsEveryLineOutsideTheContentOfAVerbatimBlock(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        List<Row> rows = List.of(
            reported("== " + heading(language) + SPACE), kept(NOTHING), reported("* " + sentence + TAB), kept(NOTHING),
            kept(TABLE), reported("| " + sentence + SPACE), kept(TABLE), kept(NOTHING), reported(":pool-size: 10 "),
            kept(NOTHING), reported("[NOTE] "), kept(sentence), kept(NOTHING), reported("// " + sentence + SPACE),
            kept(NOTHING), kept("////"), reported(sentence + SPACE), kept("////"), kept(NOTHING), kept("++++"),
            reported("<p>" + sentence + "</p> "), kept("++++"), kept(NOTHING), reported(SPACE + TAB), kept(NOTHING),
            reported(LISTING + SPACE), kept(CODE + SPACE), kept(LISTING), kept(NOTHING), reported("```text "),
            kept(CODE + TAB), reported("``` "), kept(NOTHING), reported(LITERAL + TAB), kept(sentence + SPACE),
            kept(LITERAL)
        );
        assertEquals(Row.reportedNumbers(rows), lines(checked(root, language, Row.body(rows))));
    }

    /*
     * The content of each kind of listing and literal block is shown as written: delimited ones, one
     * delimited longer than the shortest form and holding the shortest form as content, a fenced block,
     * an indented paragraph, paragraphs styled as source, listing and literal, and a block in a cell.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesTheContentOfEveryListingAndLiteralBlock(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        String body = String.join(
            NEWLINE, LISTING, CODE + SPACE + SPACE, NOTHING, TAB, LISTING, NOTHING, "......", sentence + SPACE, LITERAL,
            "......", NOTHING, "------", LISTING + SPACE + SPACE, CODE + SPACE, "------", NOTHING, "```java",
            CODE + ";" + TAB, "```", NOTHING, SPACE + sentence + SPACE, NOTHING, "[source,java]", CODE + "; ",
            NOTHING, "[listing]", CODE + SPACE, NOTHING, "[literal]", sentence + SPACE, NOTHING, TABLE, "a|",
            LISTING, CODE + SPACE, LISTING, TABLE
        );
        assertEquals(List.of(), checked(root, language, body));
    }

    /*
     * A conditional directive inside a block is taken out before the parse, so the parse counts fewer
     * lines of content than the delimiters hold. Every line between the delimiters is still content.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesContentThatAConditionalDirectiveInterrupts(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        String body = String.join(
            NEWLINE, LISTING, "ifdef::backend-pdf[]", sentence + SPACE, "endif::[]", CODE + SPACE, CODE + TAB, LISTING
        );
        assertEquals(List.of(), checked(root, language, body));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesSpacesThatStandInsideALine(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        String body = String.join(
            NEWLINE, sentence.replace(SPACE, "   "), NOTHING, sentence + " +", sentence, NOTHING, TAB + sentence,
            NOTHING, sentence + " {empty}"
        );
        assertEquals(List.of(), checked(root, language, body));
    }

    /*
     * A directive line is replaced by what it takes, yet it is a line its author wrote and is read as
     * one, inside a listing block as well. A line of the included file names that file, and a file
     * included twice is reported once at each line it writes. The content of a listing block made of
     * an included file is shown as written, like any other content.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void readsTheDirectiveLinesAndTheLinesOfAnIncludedFile(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        Files.writeString(root.resolve(CHAPTER), sentence + NEWLINE + sentence + " \n");
        Files.writeString(root.resolve("code.txt"), CODE + " \n");
        Path file = Files.writeString(
            root.resolve(document(language)), String.join(
                NEWLINE, "= " + title(language), NOTHING, "include::chapter.adoc[] ", NOTHING,
                "include::chapter.adoc[]",
                NOTHING, LISTING, "include::code.txt[]\t", LISTING, NOTHING
            )
        );
        List<Finding> found = parsedFindings(root, file, language);
        assertEquals(
            List.of(
                CHAPTER + ":2:" + (sentence.length() + 1), file.getFileName() + ":3:24", file.getFileName() + ":8:20"
            ),
            found.stream().map(TrailingWhitespaceTest::place).sorted().toList()
        );
    }

    /*
     * A directive that selects part of a file incorporates that part alone, so a line it leaves out is
     * no line of the document.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    @SneakyThrows
    void leavesALineThatAnIncludeSelectionLeavesOut(Language language, @TempDir Path root) {
        String sentence = sentence(language);
        Files.writeString(root.resolve(CHAPTER), sentence + NEWLINE + sentence + " \n");
        Path file = Files.writeString(
            root.resolve(document(language)), "= " + title(language) + "\n\ninclude::chapter.adoc[lines=1]\n"
        );
        assertEquals(List.of(), parsedFindings(root, file, language));
    }

    private static List<Finding> checked(Path root, Language language, String body) {
        return new LanguageText(root, language).checked(new TrailingWhitespace(), body);
    }

    private static List<Finding> parsedFindings(Path root, Path file, Language language) {
        ProjectRepository repository = new ProjectRepository(root);
        ParsedDocument parsed = new DocumentParse(repository, repository.required(file), language).parsed();
        return new TrailingWhitespace().findings(parsed);
    }

    private static List<Integer> lines(List<Finding> found) {
        return found.stream().map(finding -> finding.span().startLine() - ABOVE).toList();
    }

    private static String place(Finding finding) {
        SourceSpan span = finding.span();
        return "%s:%d:%d".formatted(span.path(), span.startLine(), span.startColumn());
    }

    private static Row reported(String text) {
        return new Row(text, true);
    }

    private static Row kept(String text) {
        return new Row(text, false);
    }

    private static String sentence(Language language) {
        return language == Language.ENGLISH ? "The pool holds ten connections." : "Pula ma dziesięć połączeń.";
    }

    private static String heading(Language language) {
        return language == Language.ENGLISH ? "Connection pool" : "Pula połączeń";
    }

    private static String title(Language language) {
        return language == Language.ENGLISH ? "Document" : "Dokument";
    }

    private static String document(Language language) {
        return language == Language.ENGLISH ? "document.adoc" : "dokument.pl.adoc";
    }

    /**
     * One line of a body, declared beside its text as a line the rule reports or keeps.
     *
     * @param text     the line, without its line terminator
     * @param reported whether the rule is expected to report the line
     */
    private record Row(String text, boolean reported) {

        static String body(List<Row> rows) {
            return rows.stream().map(Row::text).collect(Collectors.joining(NEWLINE));
        }

        static List<Integer> reportedNumbers(List<Row> rows) {
            return IntStream.range(0, rows.size()).filter(index -> rows.get(index).reported())
                .map(index -> index + 1).boxed().toList();
        }
    }
}
