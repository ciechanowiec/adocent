package eu.ciechanowiec.adocent.rule.structure.heading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.StructureHeadingMessage;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A section heading opening with a typed number or letter, read alike in both languages.
 */
class HeadingNumberTest {

    private static final HeadingNumber RULE = new HeadingNumber();

    @TempDir
    private Path root;

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|== 1. Configuring the Pool|1.|4-6",
            "ENGLISH|=== 2.1. Pool Size|2.1.|5-9",
            "ENGLISH|== 2.1 Overview|2.1|4-7",
            "ENGLISH|== 1) Drop|1)|4-6",
            "ENGLISH|== a) Scope|a)|4-6",
            "ENGLISH|== A. Introduction|A.|4-6",
            "ENGLISH|== IV. Results|IV.|4-7",
            "ENGLISH|== iv) Details|iv)|4-7",
            "ENGLISH|== (1) Scope|(1)|4-7",
            "ENGLISH|== (a) Range|(a)|4-7",
            "ENGLISH|== 10. Summary|10.|4-7",
            "ENGLISH|== 2.0 Release Notes|2.0|4-7",
            "ENGLISH|== J. Smith's Method|J.|4-6",
            "POLISH|=== 1. Uzyskanie auth challenge|1.|5-7",
            "POLISH|=== 2.1. Uwierzytelnianie tokenem|2.1.|5-9",
            "POLISH|== 2.1 Przegląd|2.1|4-7",
            "POLISH|== 1) Upadek|1)|4-6",
            "POLISH|== a) Zakres|a)|4-6",
            "POLISH|== A. Wprowadzenie|A.|4-6",
            "POLISH|== IV. Konfiguracja|IV.|4-7",
            "POLISH|== iv) Szczegóły|iv)|4-7",
            "POLISH|== (1) Zakres|(1)|4-7",
            "POLISH|== (a) Przedział|(a)|4-7",
            "POLISH|== 3. Pułk Strzelców Podhalańskich|3.|4-6",
            "POLISH|== 2.1.  Dwie spacje|2.1.|4-9",
            "ENGLISH|== § 1. General Provisions|§ 1.|4-8",
            "ENGLISH|== § 2 Confidential Information|§ 2|4-7",
            "POLISH|== § 1. Postanowienia ogólne|§ 1.|4-8",
            "POLISH|== § 2 Informacje poufne|§ 2|4-7",
            "POLISH|== § 12 Postanowienia końcowe|§ 12|4-8",
            "POLISH|== § 2a Zmiana umowy|§ 2a|4-8",
            "POLISH|== §3 Zakres|§3|4-6",
            "ENGLISH|== Art. 27. Withdrawal|Art. 27.|4-12",
            "ENGLISH|== Art. 3 Definitions|Art. 3|4-10",
            "POLISH|== Art. 27. Odstąpienie od umowy|Art. 27.|4-12",
            "POLISH|== Art. 3 Definicje|Art. 3|4-10",
            "POLISH|== Art. 12a Zmiana regulaminu|Art. 12a|4-12",
            "POLISH|== Art.5 Zakres|Art.5|4-9",
            "ENGLISH|== *1. Overview*|1.|5-7",
            "POLISH|== *1. Przegląd*|1.|5-7"
        }
    )
    void reportsTheTypedLabelWithItsRemoval(Language language, String heading, String label, String columns) {
        List<Finding> found = this.findings(language, heading);
        assertEquals(1, found.size(), heading);
        Finding finding = found.getFirst();
        assertEquals(
            WordingCatalog.carried().formatted(StructureHeadingMessage.TYPED_LABEL, language, label),
            finding.message()
        );
        assertEquals(columns, finding.span().startColumn() + "-" + finding.span().endColumn());
        assertEquals(Optional.of(""), finding.replacement());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|== *1.* Overview|1.|5",
            "ENGLISH|== _a)_ Scope|a)|5",
            "POLISH|== *1.* Przegląd|1.|5",
            "POLISH|== _a)_ Zakres|a)|5"
        }
    )
    void readsALabelThroughEmphasisWithoutARepair(Language language, String heading, String label, int start) {
        List<Finding> found = this.findings(language, heading);
        assertEquals(1, found.size(), heading);
        assertEquals(start, found.getFirst().span().startColumn());
        assertTrue(found.getFirst().message().contains("\"" + label + "\""));
        assertEquals(Optional.empty(), found.getFirst().replacement());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|== 2024 in Review",
            "ENGLISH|== 5G Networks",
            "ENGLISH|== 3D Printing",
            "ENGLISH|== A Guide to Caching",
            "ENGLISH|== II World War Memorials",
            "ENGLISH|== 1.5 GHz Processors",
            "ENGLISH|== I/O Scheduling",
            "ENGLISH|== X-ray Imaging",
            "ENGLISH|== OK. Let's Start Simple",
            "ENGLISH|== U.S. Policy",
            "ENGLISH|== 10.07.2025 Update",
            "ENGLISH|== 1 Background",
            "ENGLISH|== `1.` Literal",
            "ENGLISH|=== 1.",
            "ENGLISH|== § 5 of the Lease",
            "ENGLISH|== Art. 5 of the Lease",
            "ENGLISH|== Art. 6 GDPR in Practice",
            "POLISH|== 2024 w liczbach",
            "POLISH|== § 5 umowy a prawo konsumenckie",
            "POLISH|== § 5 ust. 2 umowy",
            "POLISH|== Art. 5 ust. 2 umowy",
            "POLISH|== Art. 6 RODO w praktyce",
            "POLISH|== Art. 415 KC w orzecznictwie",
            "POLISH|== Art. 30 Konstytucji a wolność słowa",
            "POLISH|== Art. 2 Konstytucja w sądzie",
            "POLISH|== § 4 KC",
            "POLISH|== Art. 23 k.c.",
            "POLISH|== 5G w Polsce",
            "POLISH|== 800+ dla rodzin",
            "POLISH|== II wojna światowa",
            "POLISH|== 18. urodziny",
            "POLISH|== 2. połowa XX wieku",
            "POLISH|== 2,5 mln odbiorców",
            "POLISH|== 2.5 mln odbiorców",
            "POLISH|== 10.07.2025 Aktualizacja",
            "POLISH|== Rozdział 1: Przepisy ogólne",
            "POLISH|== § 1.",
            "POLISH|== Art. 27.",
            "POLISH|=== 2.1."
        }
    )
    void leavesWordingAndUnlabelledNumbers(Language language, String heading) {
        assertEquals(List.of(), this.findings(language, heading), heading);
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "ENGLISH|= 1. Document Title\\n\\nText.\\n\\n[discrete]\\n== 1. Aside\\n\\nText.",
            "POLISH|= 1. Tytuł dokumentu\\n\\nTekst.\\n\\n[discrete]\\n== 1. Dygresja\\n\\nTekst."
        }
    )
    void leavesTheTitleAndDiscreteHeadingsUnnumbered(Language language, String document) {
        assertEquals(
            List.of(),
            new StructureWorkspace(this.root, language).raised(document.replace("\\n", "\n") + "\n", RULE)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {"ENGLISH|=== 1.", "POLISH|=== § 1.", "POLISH|=== Art. 27.", "POLISH|=== 2.1."}
    )
    void leavesALabelWithoutWordingToTheHeadingPunctuationRule(Language language, String heading) {
        String document = "= Notes\n\n== Part\n\n" + heading + "\n\nText.\n";
        StructureWorkspace workspace = new StructureWorkspace(this.root, language);
        assertEquals(List.of(), workspace.raised(document, RULE));
        assertEquals(1, workspace.raised(document, new HeadingPunctuation(new Vocabulary(Set.of()))).size());
    }

    private List<Finding> findings(Language language, String heading) {
        String document = "= Notes\n\n" + (heading.startsWith("===") ? "== Part\n\n" : "") + heading + "\n\nText.\n";
        return RULE.findings(new StructureWorkspace(this.root, language).parsed(document));
    }
}
