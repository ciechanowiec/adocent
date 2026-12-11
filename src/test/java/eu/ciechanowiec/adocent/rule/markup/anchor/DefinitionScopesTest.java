package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DefinitionScopesTest {

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    private static final String DEFINITION = "A [[budget]]_Approved Budget_ is a spending limit.\n\n";

    private static final String LINKED = "The defined term xref:#budget[Approved Budget] names the cap.";

    private static final String BARE = "The defined term Approved Budget names the cap.";

    @ParameterizedTest
    @ValueSource(
        strings = {
            """
                The defined term xref:#budget[Approved
                Budget] names the cap.
                The defined term \
                Approved Budget occurs later.""",
            """
                The defined term xref:#budget[Approved Budget,role=jump] names the cap.
                The \
                defined term Approved Budget occurs later."""
        }
    )
    void keepsWrappedAndOptionBearingLinksInTheirParagraph(String body, @TempDir Path root) {
        assertEquals(List.of(), findings(root, body));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            """
                The defined term xref:#budget[Approved Budget] names the cap.

                The defined \
                term Approved Budget occurs later.""",
            """
                . The defined term xref:#budget[Approved Budget] names the cap.
                . The defined \
                term Approved Budget occurs later.""",
            """
                . The defined term xref:#budget[Approved Budget] names the cap.
                +
                The defined \
                term Approved Budget occurs later.""",
            """
                [cols="1,1"]
                |===
                |The defined term xref:#budget[Approved Budget] names the \
                cap. |The defined term Approved Budget occurs later.
                |===\
                """,
            """
                [cols="a"]
                |===
                |The defined term xref:#budget[Approved Budget] names the \
                cap.

                The defined term Approved Budget occurs later.
                |===\
                """
        }
    )
    void restartsAtEveryNativeProseOwner(String body, @TempDir Path root) {
        List<Finding> findings = findings(root, body);
        assertEquals(1, findings.size());
        String written = "= Terms\n\n" + DEFINITION + body + "\n";
        int start = written.lastIndexOf("Approved Budget occurs later");
        String before = written.substring(0, start);
        assertEquals(
            1 + before.chars().filter(character -> character == '\n').count(), findings.getFirst().span().startLine()
        );
        assertEquals(start - before.lastIndexOf('\n'), findings.getFirst().span().startColumn());
    }

    @Test
    void statesInTheLanguageOfTheTextThatAListItemNeedsItsOwnFirstLink(@TempDir Path root) {
        ParsedDocument english = DefinitionUseTest.parsed(
            root, DEFINITION + ". " + LINKED + "\n. The defined term Approved Budget occurs later.", Language.ENGLISH
        );
        assertEquals(
            List.of(
                "Write the first use of the defined term 'Approved Budget' in this paragraph as "
                    + "xref:#budget[Approved Budget]; each list item, table cell and paragraph attached to a list "
                    + "item counts as a paragraph"
            ), new DefinitionUse(EMPTY).findings(english).stream().map(Finding::message).toList()
        );
        ParsedDocument polish = DefinitionUseTest.parsed(
            root, """
                [[budget]]_Zatwierdzony Budżet_ to limit wydatków.

                . Zdefiniowany termin xref:#budget[Zatwierdzony Budżet] określa limit.
                . Limit określa zdefiniowany termin Zatwierdzony Budżet.""", Language.POLISH
        );
        assertEquals(
            List.of(
                "Pierwsze użycie terminu zdefiniowanego 'Zatwierdzony Budżet' w tym akapicie zapisz jako "
                    + "xref:#budget[Zatwierdzony Budżet]; każda pozycja listy, komórka tabeli i akapit dołączony do "
                    + "pozycji listy to osobny akapit"
            ), new DefinitionUse(EMPTY).findings(polish).stream().map(Finding::message).toList()
        );
    }

    @Test
    @SneakyThrows
    void keepsAParagraphComposedAcrossAnInclude(@TempDir Path root) {
        Files.writeString(root.resolve("use.adoc"), BARE + "\n");
        assertEquals(List.of(), findings(root, LINKED + "\ninclude::use.adoc[]"));
    }

    @Test
    @SneakyThrows
    void retainsRepeatedIncludeOccurrencesAndOriginalLocations(@TempDir Path root) {
        Files.writeString(root.resolve("use.adoc"), BARE + "\n");
        List<Finding> findings = findings(root, "include::use.adoc[]\n\ninclude::use.adoc[]");
        assertEquals(2, findings.size());
        assertEquals(List.of(1, 1), findings.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(
            List.of("use.adoc", "use.adoc"), findings.stream().map(
                finding -> finding.span().path().getFileName().toString()
            ).toList()
        );
    }

    @Test
    @SneakyThrows
    void recognizesAWrappedDeclarationAcrossAnInclude(@TempDir Path root) {
        Files.writeString(root.resolve("name.adoc"), "Budget_ is a spending limit.\n");
        ParsedDocument document = DefinitionUseTest.parsed(
            root,
            "A [[budget]]_Approved\ninclude::name.adoc[]\n\nThe team checks xref:#budget[approved budget].",
            Language.ENGLISH
        );
        assertEquals(
            List.of("Approved Budget"), new DefinitionInventory(document, EMPTY).terms().stream().map(
                DefinitionTerm::name
            ).toList()
        );
        assertEquals(1, new DefinitionUse(EMPTY).findings(document).size());
    }

    @Test
    void cannotCompleteADeclarationAcrossIndependentItems(@TempDir Path root) {
        ParsedDocument document = DefinitionUseTest.parsed(
            root,
            """
                . A [[budget]]_Approved
                . Budget_ is a spending limit.

                The team checks \
                xref:#budget[approved budget].""",
            Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionInventory(document, EMPTY).terms());
    }

    @Test
    void preservesWrappedCodeAndQuotedDeclarations(@TempDir Path root) {
        ParsedDocument document = DefinitionUseTest.parsed(
            root,
            "`A [[budget]]_Approved Budget_\nis a spending limit.`\n\nUse xref:#budget[approved budget].",
            Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionInventory(document, EMPTY).terms());
        ParsedDocument quoted = DefinitionUseTest.parsed(
            root,
            "____\n" + DEFINITION + "____\n\nUse xref:#budget[approved budget].", Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionInventory(quoted, EMPTY).terms());
    }

    @Test
    void distinguishesWrappedMidSentenceAndNewSentenceCase(@TempDir Path root) {
        String definition = "A [[deposit]]_rental deposit_ is a sum held as security.\n\n";
        String use = "xref:#deposit[Rental deposit] secures payment.";
        ParsedDocument middle = DefinitionUseTest.parsed(
            root, definition + "The tenant pays a\n" + use, Language.ENGLISH
        );
        assertEquals(1, new DefinitionUse(EMPTY).findings(middle).size());
        assertEquals(6, new DefinitionUse(EMPTY).findings(middle).getFirst().span().startLine());
        assertEquals(1, new DefinitionUse(EMPTY).findings(middle).getFirst().span().startColumn());
        ParsedDocument initial = DefinitionUseTest.parsed(
            root, definition + "The tenant signs.\n" + use, Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(initial));
    }

    @Test
    @SneakyThrows
    void distinguishesIncludedMidSentenceAndNewSentenceCase(@TempDir Path root) {
        Files.writeString(root.resolve("use.adoc"), "xref:#deposit[Rental deposit] secures payment.\n");
        String definition = "A [[deposit]]_rental deposit_ is a sum held as security.\n\n";
        ParsedDocument middle = DefinitionUseTest.parsed(
            root, definition + "The tenant pays a\ninclude::use.adoc[]", Language.ENGLISH
        );
        List<Finding> findings = new DefinitionUse(EMPTY).findings(middle);
        assertEquals(1, findings.size());
        assertEquals("use.adoc", findings.getFirst().span().path().getFileName().toString());
        assertEquals(1, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
        ParsedDocument initial = DefinitionUseTest.parsed(
            root, definition + "The tenant signs.\ninclude::use.adoc[]", Language.ENGLISH
        );
        assertEquals(List.of(), new DefinitionUse(EMPTY).findings(initial));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            """
                . Zdefiniowany termin xref:#limit[Limit Dnia] oznacza kwotę.
                +
                Zdefiniowany \
                termin Limit Dnia obowiązuje.""",
            """
                [cols="1,1"]
                |===
                |Zdefiniowany termin xref:#limit[Limit Dnia] oznacza \
                kwotę. |Zdefiniowany termin Limit Dnia obowiązuje.
                |===\
                """,
            """
                Zdefiniowany termin xref:#limit[Limit Dnia] oznacza kwotę.

                Zdefiniowany \
                termin Limit Dnia obowiązuje."""
        }
    )
    void restartsPolishExplicitNamingInEachNativeParagraph(String body, @TempDir Path root) {
        ParsedDocument document = DefinitionUseTest.parsed(
            root,
            "[[limit]]_Limit Dnia_ to kwota przyjęta przez radę.\n\n" + body, Language.POLISH
        );
        assertEquals(1, new DefinitionUse(EMPTY).findings(document).size());
    }

    private static List<Finding> findings(Path root, String body) {
        return new DefinitionUse(EMPTY).findings(DefinitionUseTest.parsed(root, DEFINITION + body, Language.ENGLISH));
    }
}
