package eu.ciechanowiec.adocent.rule.markup;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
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
            "See \\xref:#fees[] and xref:#dates[]."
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

    @SneakyThrows
    private static List<Finding> findings(Path workspace, String prose) {
        Path input = workspace.resolve("agreement.adoc");
        Files.writeString(input, "= Agreement\n\n" + prose + "\n" + TARGETS);
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        return new SectionReferenceQualifier().findings(document);
    }
}
