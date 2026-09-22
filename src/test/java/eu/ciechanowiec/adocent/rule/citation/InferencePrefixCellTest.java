package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The cells of a table row are written on one line, so a marker in the last cell would otherwise sit
 * on the figures every cell before it states. A claim begins where its own cell begins, and a figure
 * another cell states is that cell's claim rather than this one's. A figure written inside the cell
 * the marker stands in is still the claim of that marker.
 */
class InferencePrefixCellTest {

    private static final String QUOTED = "sign-in for the editors";

    @Test
    void readsNoFigureOfAnotherCellAsPartOfTheClaim(@TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, "|L3 |3 |Sign-in for the editors"));
    }

    @Test
    void readsAFigureOfTheCellItselfAsPartOfTheClaim(@TempDir Path workspace) {
        assertEquals(
            List.of(
                "The claim states \"7\", which no quote the footnote cites states, so the claim is an"
                    + " inference and its footnote opens with \"Inferred from:\""
            ),
            raised(workspace, "|L3 |3 |Sign-in for the 7 editors")
        );
    }

    @Test
    void keepsAnotherCellsFigureOutOfAWrappedClaim(@TempDir Path workspace) {
        assertEquals(List.of(), raised(workspace, "|L3 |3 |Sign-in for\nthe editors"));
    }

    private static List<String> raised(Path workspace, String row) {
        String document = """
            = Notes

            [cols="1,1,4",options="header"]
            |===
            |Ref |Days |Capability

            %s.footnote:signin[<<spec>>, section 2: "+%s+".]
            |===

            [[bibliography]]
            == Sources

            . [[spec,Specification]]_Specification_
            [horizontal.source-fields]
            Title:: the specification of the site
            Type:: Specification
            System:: the site
            Author:: the client
            Date:: 2026-07-27
            Status:: final
            """.formatted(row, QUOTED);
        return new CitationWorkspace(workspace).raised(document, new InferencePrefix());
    }
}
