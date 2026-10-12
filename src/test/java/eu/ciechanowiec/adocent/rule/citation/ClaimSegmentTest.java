package eu.ciechanowiec.adocent.rule.citation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Boundaries that keep one claim segment from absorbing another.
 */
@ParameterizedClass
@EnumSource(Language.class)
class ClaimSegmentTest {

    private final Language language;

    ClaimSegmentTest(Language language) {
        this.language = language;
    }

    @Test
    void separatesClaimsWrittenOnTheSameSourceLine(@TempDir Path workspace) {
        String document = ("= Notes%n%nThe first count is 12.footnote:first[<<source>>, row: \"+12+\".] "
            + "The second count is 13.footnote:second[<<source>>, row: \"+13+\".]%n").formatted();
        List<ClaimSegment> segments = segments(workspace, document);
        assertEquals(List.of(1, 1), segments.stream().map(segment -> segment.footnotes().size()).toList());
    }

    @Test
    @SneakyThrows
    void stopsBeforeAFootnoteFromAnotherSourceFile(@TempDir Path workspace) {
        Files.writeString(
            workspace.resolve("chapter.adoc"),
            "footnote:chapter[<<source>>, row: \"+chapter evidence+\".]%n".formatted()
        );
        String document = """
            = Notes

            The main count is 12.footnote:main[<<source>>, row: "+12+".]

            include::chapter.adoc[]
            """;
        List<ClaimSegment> segments = segments(workspace, document);
        assertEquals(List.of(1), segments.stream().map(segment -> segment.footnotes().size()).toList());
    }

    @Test
    void retainsWrappedClaimsAndStopsAtThePreviousSentence(@TempDir Path workspace) {
        String document = """
            = Notes

            A first sentence. All hosts
            use the gate.\
            footnote:[<<source>>, line 1: "+Hosts use the gate.+".]
            """;
        List<ClaimSegment> segments = segments(workspace, document);
        assertEquals("All hosts\nuse the gate.", segments.getFirst().claim());
    }

    private List<ClaimSegment> segments(Path workspace, String document) {
        CitationReading reading = new CitationReading(new CitationWorkspace(workspace, this.language).parsed(document));
        return ClaimSegment.in(reading.footnotes());
    }
}
