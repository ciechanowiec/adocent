package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Anchor;
import eu.ciechanowiec.adocent.facts.SourceLine;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Native declaration validity is distinct from complete lowercase-kebab naming.
 */
class AnchorIdentifierTest {

    @ParameterizedTest
    @CsvSource(
        textBlock = """
            annual-report, true, true
            zrodlo-2026, true, true
            źródło-2026, true, false
            żółć-źródła, true, false
            Żółć-źródła, true, false
            annual_report, true, false
            annual.report:2026, true, false
            annual--report, true, false
            annual-, true, false
            -annual, false, false
            2026-report, false, false
            annual report, false, false
            """
    )
    void separatesNativeSpellingFromPolicy(String written, boolean declared, boolean kebab) {
        AnchorIdentifier identifier = new AnchorIdentifier(written);
        assertEquals(declared, identifier.declared());
        assertEquals(kebab, identifier.kebab());
    }

    @Test
    void retainsAbsentEmptyAndWhitespaceOnlyLabelStates() {
        List<AnchorDeclaration> declarations = new AnchorDeclarations(
            new SourceLine(Path.of("chapter.adoc"), 1, "[[absent]] [[empty,]] [[blank, ]] [[nbsp, ]] [[narrow, ]]")
        ).all();
        assertEquals(
            List.of(Optional.empty(), Optional.of(""), Optional.of(" "), Optional.of(" "), Optional.of(" ")),
            declarations.stream().map(AnchorDeclaration::label).toList()
        );
        assertEquals(
            List.of(true, false, true, true, true), declarations.stream().map(AnchorDeclaration::declared).toList()
        );
        assertEquals(
            List.of("absent", "blank", "nbsp", "narrow"), declarations.stream().flatMap(item -> item.anchor().stream())
                .map(Anchor::id).toList()
        );
        assertEquals(List.of("", "", "", "", ""), declarations.stream().map(AnchorDeclaration::labelText).toList());
    }

    @Test
    void preservesMeaningfulLabelsWithNonbreakingSpaceEdges() {
        AnchorDeclaration declaration = new AnchorDeclarations(
            new SourceLine(Path.of("chapter.adoc"), 1, "[[record, Record ]]")
        ).all().getFirst();
        assertEquals(" Record ", declaration.labelText());
        assertEquals(Optional.of(" Record "), declaration.anchor().orElseThrow().referenceText());
    }
}
