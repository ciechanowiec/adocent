package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SectionReferenceQualifierTest {

    private static final String TARGETS = """

        [[dates]]
        == Payment Dates

        [[fees]]
        == Fees

        [[chapter]]
        == Chapter IV: Field Methods

        [[appendix]]
        == Appendix

        [[numbered]]
        == Section 2: Measurements

        [[overridden,Section A: Measurements]]
        == Measurements

        [[topic]]
        == Section Boundaries

        [[appendix-topic]]
        == Appendix Format

        [[misleading,Payment Schedule]]
        == Section 3: Payments
        """;

    private static final String POLISH_TARGETS = """

        [[terminy]]
        == Terminy płatności

        [[oplaty]]
        == Opłaty

        [[zalacznik]]
        == Załącznik: wzór umowy

        [[numerowana]]
        == Sekcja 2: Pomiary
        """;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See the section xref:#dates[].",
            "See the xref:#dates[] section.",
            "See the *Section* xref:#dates[].",
            "See the xref:#dates[] _section_.",
            "See the sections xref:#dates[],\nand xref:#fees[].",
            "See the xref:#dates[] and xref:#fees[] sections.",
            "See the section xref:#dates[] and the section xref:#fees[].",
            "See xref:#chapter[], xref:#appendix[], and xref:#numbered[].",
            "The sections xref:#numbered[], xref:#overridden[], and xref:#appendix[] follow.",
            "Follow the xref:#dates[payment schedule].",
            "See xref:#misleading[].",
            "See xref:#misleading[Section 3: Payments].",
            "See xref:#dates[ ].",
            "See xref:other.adoc#dates[].",
            "See xref:#missing[].",
            "[[amount]]The payment is due today.\n\nSee xref:#amount[].",
            "xref:#dates[], xref:#fees[]",
            ". xref:#dates[]\n. xref:#fees[]",
            ". The list follows.\n.. xref:#dates[]\n.. xref:#fees[]\n.. link:other.html[Other dates]",
            ". xref:#dates[Payment dates]\n. xref:#fees[Fees]",
            ". xref:dates[Payment dates]\n. xref:fees[Fees]",
            ". The list follows.\n.. xref:dates[Payment dates]\n.. xref:fees[Fees]",
            ". xref:dates[Payment dates]\n. xref:fees[Fees]\n. https://example.com[Dates^]",
            ". The list follows.\n.. xref:dates[Payment dates]\n.. xref:fees[Fees]\n.. https://example.com[Dates^]",
            "See `xref:#dates[]` and +xref:#fees[]+.",
            "----\nSee xref:#dates[].\n----",
            "// See xref:#dates[].",
            "== See xref:#dates[]",
            "[[current]]\n== Current\n\nSee xref:#current[]."
        }
    )
    void acceptsClearReferencesAndLeavesOtherOwnersAlone(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), findings(workspace, prose), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "See xref:#dates[].",
            "See the chapter xref:#dates[].",
            "See the appendix xref:#dates[].",
            "See the section xref:#dates[] section.",
            "See xref:#topic[].",
            "See xref:#appendix-topic[].",
            "The section ends here. See xref:#dates[].",
            "See the section xref:#dates[]. Also see xref:#fees[].",
            "See the section xref:#dates[] and xref:#fees[].",
            "See the section xref:#dates[], but consult xref:#fees[].",
            ". See xref:#dates[].",
            ". See the section xref:#dates[].\n+\nSee xref:#fees[].",
            "|===\n|Section |See xref:#dates[].\n|===",
            "The sections explain the rules.\n\nxref:#dates[] explains payment dates.",
            "The section `label` xref:#dates[] explains payment dates.",
            "See \\xref:#fees[] and xref:#dates[].",
            ". xref:#dates[]\n. The fees follow the dates.",
            ". xref:#dates[]\n. https://example.com[Dates^] explains the dates.",
            ". xref:#dates[]\n. See https://example.com[Dates^]."
        }
    )
    void reportsTheUnqualifiedOrDoublyQualifiedReference(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, prose).size(), prose);
    }

    @Test
    void requiresQualifiersInSeparateBareReferenceCells(@TempDir Path workspace) {
        assertEquals(2, findings(workspace, "|===\n|xref:#dates[] |xref:#fees[]\n|===").size());
    }

    @Test
    void reportsEveryMemberOfAnUnqualifiedGroup(@TempDir Path workspace) {
        assertEquals(2, findings(workspace, "See xref:#dates[] and xref:#fees[].").size());
    }

    @Test
    void reportsEachReferenceOnlyOnceWhenAGroupHasTwoQualifiers(@TempDir Path workspace) {
        assertEquals(2, findings(workspace, "See the sections xref:#dates[] and xref:#fees[] sections.").size());
    }

    @Test
    void preservesTheColumnAfterALineWrap(@TempDir Path workspace) {
        Finding finding = findings(workspace, "Payment dates appear in\nxref:#dates[].").getFirst();
        assertEquals(4, finding.span().startLine());
        assertEquals(1, finding.span().startColumn());
    }

    @Test
    @SneakyThrows
    void preservesTheIncludedFileLocation(@TempDir Path workspace) {
        Files.writeString(workspace.resolve("detail.adoc"), "See xref:#dates[].\n");
        Finding finding = findings(workspace, "include::detail.adoc[]").getFirst();
        assertEquals("detail.adoc", finding.span().path().getFileName().toString());
        assertEquals(1, finding.span().startLine());
        assertEquals(5, finding.span().startColumn());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zasady opisano w sekcji xref:#terminy[].",
            "Zobacz sekcję xref:#terminy[].",
            "Zasady opisano w sekcjach xref:#terminy[] i xref:#oplaty[].",
            "Wzór podano w xref:#zalacznik[].",
            "Zobacz xref:#numerowana[].",
            "Zobacz xref:#terminy[harmonogram płatności].",
            ". xref:#terminy[]\n. xref:#oplaty[]",
            ". Lista sekcji.\n.. xref:#terminy[Terminy płatności]\n.. xref:#oplaty[Opłaty]",
            ". xref:#terminy[]\n. xref:#oplaty[]\n. https://example.com[Daty^]"
        }
    )
    void acceptsPolishQualifiersBeforeTheTitle(String prose, @TempDir Path workspace) {
        assertEquals(List.of(), polish(workspace, prose), prose);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Zobacz xref:#terminy[].",
            "Zobacz xref:#terminy[] w sekcji.",
            "Zobacz rozdział xref:#terminy[].",
            "Zasady opisano w sekcji xref:#terminy[]. Zobacz też xref:#oplaty[].",
            ". xref:#terminy[]\n. Opłaty następują po terminach.",
            ". xref:#terminy[]\n. https://example.com[Daty^] opisuje terminy."
        }
    )
    void reportsTheUnqualifiedPolishReference(String prose, @TempDir Path workspace) {
        assertEquals(1, polish(workspace, prose).size(), prose);
    }

    private static List<Finding> findings(Path workspace, String prose) {
        return checked(workspace, "agreement.adoc", "= Agreement\n\n" + prose + "\n" + TARGETS, Language.ENGLISH);
    }

    private static List<Finding> polish(Path workspace, String prose) {
        return checked(workspace, "umowa.pl.adoc", "= Umowa\n\n" + prose + "\n" + POLISH_TARGETS, Language.POLISH);
    }

    @SneakyThrows
    private static List<Finding> checked(Path workspace, String name, String text, Language language) {
        Path input = workspace.resolve(name);
        Files.writeString(input, text);
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), language).parsed();
        return new SectionReferenceQualifier().findings(document);
    }
}
