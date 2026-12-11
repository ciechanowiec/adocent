package eu.ciechanowiec.adocent.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.message.SourceMailMessage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The default command rejects a message locator naming a message of an archived thread that does not
 * carry the quote while another message does, reports it at the locator in the included file that
 * wrote it, and returns to the clean verdict once the locator is repaired or the thread is restored.
 */
class QuoteLocatedMailCommandTest {

    private static final String ARCHIVE = ".adocent/resources/sources/record.txt";

    private static final String THREAD = ".adocent/resources/sources/2026-09-25-0700-gates.eml";

    private static final String INCLUDED = "bibliography/entry.adoc";

    private static final String ITEM = "<<record>>, line 1: \"+The gate is open.+\"";

    private static final String GATE = "The gate is open.";

    private static final String ROAD = "The road is closed.";

    private static final String ENGLISH = "en";

    private static final String POLISH = "pl";

    private static final Map<String, String> OFFICE = Map.of(
        ENGLISH, "from Office <office@example.com> sent 25 September 2026 07:00:00 +00:00",
        POLISH, "od Office <office@example.com> z 25 września 2026 r. 07:00:00 +00:00"
    );

    private static final Map<String, String> PIOTR = Map.of(
        ENGLISH, "from Piotr Zielinski <piotr@example.com> sent 23 September 2026 09:10:00 +02:00",
        POLISH, "od Piotr Zielinski <piotr@example.com> z 23 września 2026 r. 09:10:00 +02:00"
    );

    private static final Map<String, String> ANNA = Map.of(
        ENGLISH, "from Anna Nowak <anna.nowak@example.com> sent 24 September 2026 16:45:00 +02:00",
        POLISH, "od Anna Nowak <anna.nowak@example.com> z 24 września 2026 r. 16:45:00 +02:00"
    );

    private static final Map<String, Map<String, String>> WRONG = Map.of(
        "anna.nowak@example.com, 24 September 2026 16:45 +02:00", PIOTR,
        "Anna Nowak <anna.nowak@example.com>, 24 września 2026 14:45 UTC", PIOTR,
        "office@example.com, 25 September 2026 07:00 Z", PIOTR
    );

    private static final List<String> RIGHT = List.of(
        "piotr@example.com, 23 September 2026 09:10 +02:00",
        "Piotr Zielinski <piotr@example.com>, 23 września 2026 07:10 UTC",
        "piotr@EXAMPLE.com, 23 September 2026 09:10:00 Europe/Warsaw", "piotr@example.com, 23 September 2026 09:10",
        "anna.nowak@example.com, 24 September 2026 16:46 +02:00", "page 1"
    );

    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void rejectsTheWrongMessageAndAcceptsTheMessageTheQuoteStandsIn(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        String original = Files.readString(root.resolve(INCLUDED));
        String mailed = mailed(root, original);
        WRONG.forEach(
            (locator, place) -> assertAt(
                located(run, language, mailed, locator), original, elsewhere(language, locator, place)
            )
        );
        RIGHT.forEach(
            locator -> assertEquals(ExitCode.COMPLETED, located(run, language, mailed, locator).code(), locator)
        );
        String nobody = "nobody@example.com, 23 September 2026 09:10 +02:00";
        assertEquals(
            new SourceNotation(language).said(
                SourceMailMessage.MESSAGE_NONE, nobody, THREAD, "%s, %s %s %s".formatted(
                    OFFICE.getOrDefault(language, ""), PIOTR.getOrDefault(language, ""), ENGLISH.equals(language)
                        ? "and" : "i",
                    ANNA.getOrDefault(language, "")
                )
            ),
            QuoteLocatedCommandTest.locatedAt(located(run, language, mailed, nobody), original).get("message")
                .asString()
        );
    }

    /*
     * The cited thread is changed the way a later copy of it would be, with the sentence moved from one
     * message to the other, and then restored byte for byte.
     */
    @ParameterizedTest
    @ValueSource(strings = {"en", "pl"})
    @SneakyThrows
    void followsTheQuoteFromMessageToMessageAndReturnsToTheControlVerdict(String language, @TempDir Path root) {
        CommandRun run = ArchiveIdentityCommandTest.prepared(root, language);
        Path included = root.resolve(INCLUDED);
        String original = Files.readString(included);
        String control = QuoteLocatedCommandTest.lint(run, language).output();
        assertEquals(0, LintCommandTest.findings(control).size(), control);
        String mailed = mailed(root, original);
        String thread = thread(GATE, ROAD);
        String moved = thread(ROAD, GATE);
        Files.writeString(root.resolve(THREAD), moved, StandardCharsets.ISO_8859_1);
        String piotr = "piotr@example.com, 23 September 2026 09:10 +02:00";
        String anna = "anna.nowak@example.com, 24 September 2026 16:45 +02:00";
        String cited = mailed.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, piotr)
        );
        QuoteLocatedCommandTest.committed(root, included, cited.replace(digest(thread), digest(moved)));
        assertAt(QuoteLocatedCommandTest.lint(run, language), original, elsewhere(language, piotr, ANNA));
        String repaired = mailed.replace(
            new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, anna)
        );
        QuoteLocatedCommandTest.committed(root, included, repaired.replace(digest(thread), digest(moved)));
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        Files.writeString(root.resolve(THREAD), thread, StandardCharsets.ISO_8859_1);
        QuoteLocatedCommandTest.committed(root, included, repaired);
        assertAt(QuoteLocatedCommandTest.lint(run, language), original, elsewhere(language, anna, PIOTR));
        QuoteLocatedCommandTest.committed(root, included, cited);
        assertEquals(ExitCode.COMPLETED, QuoteLocatedCommandTest.lint(run, language).code());
        QuoteLocatedCommandTest.committed(root, included, original);
        assertEquals(control, QuoteLocatedCommandTest.lint(run, language).output());
    }

    /*
     * The thread written in place of the text archive and the entry naming it and its digest, committed
     * together.
     */
    @SneakyThrows
    private static String mailed(Path root, String original) {
        String thread = thread(GATE, ROAD);
        Files.writeString(root.resolve(THREAD), thread, StandardCharsets.ISO_8859_1);
        String mailed = original.replace(ARCHIVE, THREAD).replace(recorded(original), digest(thread));
        QuoteLocatedCommandTest.committed(root, root.resolve(INCLUDED), mailed);
        return mailed;
    }

    @SneakyThrows
    private static Outcome located(CommandRun run, String language, String mailed, String locator) {
        Files.writeString(
            run.workingDirectory().resolve(INCLUDED), mailed.replace(
                new SourceNotation(language).citation(ITEM), new SourceNotation(language).item(ITEM, locator)
            )
        );
        return QuoteLocatedCommandTest.lint(run, language);
    }

    private static String elsewhere(String language, String locator, Map<String, String> place) {
        return new SourceNotation(language).said(
            SourceMailMessage.MESSAGE_ELSEWHERE, locator, THREAD, place.getOrDefault(language, "")
        );
    }

    private static void assertAt(Outcome outcome, String original, String expected) {
        assertEquals(
            expected,
            QuoteLocatedCommandTest.locatedAt(outcome, original).get("message").asString()
        );
    }

    /*
     * A digest from the office gathering Piotr's message and then Anna's, each saying one sentence.
     */
    private static String thread(String piotr, String anna) {
        return message(
            "Office <office@example.com>", "Fri, 25 Sep 2026 07:00:00 +0000", "multipart/digest; boundary=d",
            "--d\n\n" + message(
                "Piotr Zielinski <piotr@example.com>", "Wed, 23 Sep 2026 09:10:00 +0200", "text/plain", piotr
            )
                + "\n--d\n\n"
                + message("Anna Nowak <anna.nowak@example.com>", "Thu, 24 Sep 2026 16:45:00 +0200", "text/plain", anna)
                + "\n--d--\n"
        );
    }

    /*
     * Written with line feeds alone. The controlled .gitattributes has Git store every text file
     * with line feeds, so a message written with carriage returns would be committed as other bytes
     * than the file holds, and Source.GitPinned would read it as never pinned.
     */
    private static String message(String from, String date, String type, String body) {
        return "From: %s%nDate: %s%nSubject: Gates%nContent-Type: %s%n%n%s".formatted(from, date, type, body);
    }

    /*
     * The digest the entry records for the text archive it starts with.
     */
    private static String recorded(String entry) {
        String recorded = entry.lines().filter(line -> line.startsWith("SHA-256::")).findFirst().orElseThrow();
        return recorded.substring(recorded.indexOf("`+") + 2, recorded.indexOf("+`"));
    }

    @SneakyThrows
    private static String digest(String message) {
        return HexFormat.of().formatHex(
            MessageDigest.getInstance("SHA-256").digest(message.getBytes(StandardCharsets.ISO_8859_1))
        );
    }
}
