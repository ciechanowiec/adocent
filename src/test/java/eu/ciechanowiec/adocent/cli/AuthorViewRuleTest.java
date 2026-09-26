package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The author view of the document as a compiled custom rule reads it: the footnotes, the wording and
 * placement of every sentence, the words with their own spans, and the headings. Each rule below is
 * compiled against the API alone and run by a real lint, and it writes what it read into the messages
 * of its findings, so each test states what an author reading the model is given. The report orders
 * findings by where they are placed, so the messages are read in that order.
 */
class AuthorViewRuleTest {

    private static final String DOCUMENT = "README.adoc";

    private static final String RULE = "Probe";

    private static final String BIBLIOGRAPHY = """

        [[sources]]
        == Sources

        . [[known,Known Source]] Known Project. We utilize it here.
        """;

    @Test
    void givesEveryFootnoteWithItsWholeBodyAndCitationsInBothForms(@TempDir Path workspace) {
        String anonymous = "A claim.footnote:[See xref:gone[].]";
        String named = "Another claim.footnote:named[Read <<known>> and xref:#other[the other one] first.]";
        String prose = "= Title\n\n" + anonymous + "\n" + named + "\nA third claim.footnote:named[]\n";
        List<String> read = messages(
            workspace, prose,
            """
                return document.markup().footnotes().stream().map(footnote -> Finding.at(footnote,
                    footnote.id().orElse("-") + "|" + footnote.body().orElse("-") + "|" + footnote.reuse() + "|"
                        + String.join(",", footnote.citations()) + "|" + footnote.span().startLine() + ":"
                        + footnote.span().startColumn() + "-" + footnote.span().endColumn())).toList();"""
        );
        assertEquals(
            List.of(
                "-|See xref:gone[].|false|gone|3:9-" + anonymous.length(),
                "named|Read <<known>> and xref:#other[the other one] first.|false|known,other|4:15-" + named.length(),
                "named|-|true||5:15-30"
            ),
            read
        );
    }

    @Test
    void placesEverySentenceAndGivesItsWordingWithoutMarkup(@TempDir Path workspace) {
        String prose = """
            = Title

            We run `mvn` with xref:known[the guide] today.footnote:[A *plain* note.]

            * An item {version} here.

            |===
            |A cell.
            |===
            """ + BIBLIOGRAPHY;
        List<String> read = messages(
            workspace, prose,
            """
                return java.util.stream.Stream.concat(document.sentences().stream(),
                        document.markup().footnotes().stream().flatMap(footnote -> footnote.sentences().stream()))
                    .map(sentence -> Finding.at(sentence, sentence.placement() + ":" + sentence.wording() + "|"))
                    .toList();"""
        );
        assertEquals(
            List.of(
                "BODY:We run with the guide today.|", "FOOTNOTE:A *plain* note.|", "LIST_ITEM:An item here.|",
                "TABLE_CELL:A cell.|", "BIBLIOGRAPHY:|", "BIBLIOGRAPHY:|"
            ),
            read
        );
    }

    @Test
    void placesEachWordAtItsOwnColumnsAndSkipsWhatIsNotWording(@TempDir Path workspace) {
        String prose = """
            = Title

            Teams often
            utilize scripts, never `utilize`.footnote:[Some utilize notes.]
            """ + BIBLIOGRAPHY;
        List<String> read = messages(
            workspace, prose,
            """
                return java.util.stream.Stream.concat(document.sentences().stream(),
                        document.markup().footnotes().stream().flatMap(footnote -> footnote.sentences().stream()))
                    .flatMap(sentence -> sentence.words().stream())
                    .filter(word -> word.text().equalsIgnoreCase("utilize"))
                    .map(word -> Finding.at(word, word.text() + "@" + word.span().startLine() + ":"
                        + word.span().startColumn() + "-" + word.span().endLine() + ":" + word.span().endColumn()))
                    .toList();"""
        );
        assertEquals(List.of("utilize@4:1-4:7", "utilize@4:49-4:55"), read);
    }

    @Test
    void givesTheHeadingWordsOutsideTheSentencesOfTheDocument(@TempDir Path workspace) {
        String prose = "= Title\n\n== Utilizing `utilize` for xref:known[The Guide]\n\nBody text.\n" + BIBLIOGRAPHY;
        List<String> read = messages(
            workspace, prose,
            """
                java.util.List<Finding> found = new java.util.ArrayList<>();
                found.add(Finding.at(document, "headings in sentences " + document.sentences().stream()
                    .filter(sentence -> sentence.placement() == Placement.HEADING).count()));
                document.sections().stream().map(Section::title).forEach(title -> found.add(Finding.at(title,
                    title.placement() + ":" + title.wording() + ":" + title.words().stream()
                        .map(word -> word.text() + "@" + word.span().startColumn() + "-" + word.span().endColumn())
                        .collect(java.util.stream.Collectors.joining(",")))));
                return found;"""
        );
        assertEquals(
            List.of(
                "headings in sentences 0",
                "HEADING:Utilizing for The Guide:Utilizing@4-12,for@24-26,The@39-41,Guide@43-47",
                "HEADING:Sources:Sources@4-10"
            ),
            read
        );
    }

    private static List<String> messages(Path workspace, CharSequence prose, String body) {
        CommandRun run = CommandRun.inRepositoryAt(workspace).initialized();
        run.document(DOCUMENT, prose);
        run.rule(RULE, source(body));
        Outcome outcome = run.perform("lint", "--json", DOCUMENT);
        return StreamSupport.stream(LintCommandTest.parsed(outcome).spliterator(), false)
            .filter(finding -> "Project.Probe".equals(finding.get("rule").asString()))
            .map(finding -> finding.get("message").asString())
            .toList();
    }

    private static String source(String body) {
        return """
            import eu.ciechanowiec.adocent.api.Document;
            import eu.ciechanowiec.adocent.api.Finding;
            import eu.ciechanowiec.adocent.api.Language;
            import eu.ciechanowiec.adocent.api.Placement;
            import eu.ciechanowiec.adocent.api.Rule;
            import eu.ciechanowiec.adocent.api.RuleDescriptor;
            import eu.ciechanowiec.adocent.api.RuleId;
            import eu.ciechanowiec.adocent.api.Section;
            import java.util.List;
            import java.util.Set;

            public final class Probe implements Rule {

                @Override
                public RuleDescriptor descriptor() {
                    return new RuleDescriptor(
                        RuleId.of("Project", "Probe"), Set.of(Language.ENGLISH), "Reads the model.",
                        "The model is what a rule reads.", "Any text."
                    );
                }

                @Override
                public List<Finding> check(Document document) {
                    %s
                }
            }
            """.formatted(body);
    }
}
