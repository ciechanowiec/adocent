package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A clause-final expanded form stays written out when inline markup closes between it and the clause
 * boundary, while a contractible one is still reported around the same markup.
 */
class ContractionsClauseEndTest {

    private static final String POSITIVE = "'it is' writes out in full what a reader speaks as 'it's'";

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". [[shelf-check]]The Catalog checks the shelf in two steps: it xref:#shelf-mark[reads the shelf mark]"
                + " and then xref:#shelf-check[sorts the shelf or keeps it as it is].",
            ". The Catalog reads the shelf mark and then xref:#shelf-check[sorts the shelf or keeps it as it is],"
                + " so the reader finds the book.",
            ". The Catalog reads the shelf mark and then https://example.org/sort[sorts the shelf or keeps it as it"
                + " is^].",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it <<shelf-mark,as it is>>.",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it as it is (unsorted).",
            "The Catalog keeps the shelf as it is; the reader finds the book.",
            "The Catalog keeps the shelf as it is: unsorted.",
            "The Catalog keeps the shelf xref:#shelf-mark[as it is]; the reader finds the book.",
            "The Catalog keeps the shelf [.underline]#as it is#.",
            "The Catalog keeps the shelf as it is",
            "The Catalog keeps the shelf xref:#shelf-mark[as it is]",
            "The Catalog keeps the shelf <<shelf-mark,as it is>>\n\nThe reader finds the book."
        }
    )
    void leavesAClauseFinalItIsBeforeClosingMarkupWrittenOut(String text) {
        assertEquals(List.of(), this.findings(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it as it is.",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it as it is, so the reader finds"
                + " the book.",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it _as it is_.",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it *as it is*.",
            ". The Catalog reads the shelf mark and then sorts the shelf or keeps it as `it is`.",
            ". The Catalog asks whether the shelf is sorted and what it is."
        }
    )
    void keepsLeavingAClauseFinalItIsWithoutClosingMarkupWrittenOut(String text) {
        assertEquals(List.of(), this.findings(text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". The reading room opens when it is light outside.",
            ". The Catalog xref:#shelf-mark[opens when it is light outside].",
            "The Catalog xref:#shelf-mark[opens when it is] light outside.",
            "The Catalog opens when it is https://example.org/light[light outside].",
            "The Catalog opens when it is `light`.",
            "The Catalog opens when it is `light`",
            "The Catalog opens when it is\nlight outside.",
            "The Catalog xref:#shelf-mark[opens when it is]\nlight outside.",
            "The Catalog opens when <<shelf-mark,it is>> light outside."
        }
    )
    void stillRequiresAContractibleItIsAroundMarkup(String text) {
        assertEquals(
            List.of(POSITIVE),
            this.findings(text).stream().map(finding -> finding.message().toLowerCase(Locale.ROOT)).toList(),
            text
        );
    }

    @Test
    void reportsAContractibleItIsInsideLinkTextAtItsOwnColumn() {
        String text = ". The Catalog xref:#shelf-mark[opens when it is light outside].";
        List<Finding> findings = this.findings(text);
        assertEquals(List.of(POSITIVE), findings.stream().map(Finding::message).toList());
        assertEquals(text.indexOf("it is") + 1, findings.getFirst().span().startColumn());
    }

    @SneakyThrows
    private List<Finding> findings(String body) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        ParsedDocument parsed = new DocumentParse(
            repository, repository.required(input), Language.ENGLISH
        ).parsed();
        return new Contractions().findings(parsed);
    }
}
