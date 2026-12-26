package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Standalone blocks cannot stand between an introduction and its prose or split its numbering.
 */
@ParameterizedClass
@EnumSource(Language.class)
class InterruptedNumberingTest {

    private static final String LINE_BREAK = "\n";

    private static final String GAP = "\n\n";

    private static final String OPENING = "The note describes the gate.";

    private static final String FIRST = ". The clerk collects the forms.\n. The guard locks the door.\n";

    private static final String SECOND = ". The courier brings the parcel.\n. The office keeps the forms.\n";

    private static final String TABLE = "[cols=\"1,1\",options=\"header\"]\n|===\n|Gate |Door\n|Open |Closed\n|===";

    private final Language language;

    InterruptedNumberingTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @MethodSource("blocks")
    void requiresNumberingAndAttachmentForABlockIntroduction(String block, @TempDir Path root) {
        String body = OPENING + GAP + block + GAP + FIRST;
        List<Finding> findings = findings(root, body);
        assertEquals(List.of(1), findings.stream().map(finding -> finding.span().startLine()).toList());
        assertEquals(1, findings.getFirst().span().startColumn());
        assertTrue(
            findings.getFirst().message().contains(this.english("immediately followed", "bezpośrednio poprzedza"))
        );
        assertEquals(List.of(), findings(root, ". " + OPENING + "\n+\n" + block + LINE_BREAK + FIRST));
    }

    @ParameterizedTest
    @MethodSource("blocks")
    void reportsOneLaterGroupUntilTheInterveningBlockIsAttached(String block, @TempDir Path root) {
        String before = FIRST + LINE_BREAK + block + GAP;
        List<Finding> findings = findings(root, before + SECOND);
        assertEquals(
            List.of(before.lines().count() + 1), findings.stream()
                .map(finding -> (long) finding.span().startLine()).toList()
        );
        assertEquals(3, findings.getFirst().span().startColumn());
        assertTrue(findings.getFirst().message().contains(this.english("separate list", "osobną listę")));
        assertTrue(findings.getFirst().replacement().isEmpty());
        assertEquals(List.of(), findings(root, FIRST + "+\n" + block + LINE_BREAK + SECOND));
    }

    @ParameterizedTest
    @ValueSource(strings = {"//", "[start=3]", "[%reversed]"})
    void reportsNativeListBreaksRegardlessOfVisibleLabels(String separator, @TempDir Path root) {
        String gap = "//".equals(separator) ? "//" : TABLE + GAP + separator;
        List<Finding> findings = findings(root, FIRST + LINE_BREAK + gap + LINE_BREAK + SECOND);
        assertEquals(1, findings.size());
        assertTrue(findings.getFirst().message().contains(this.english("separate list", "osobną listę")));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "//",
            """
                // The English wording preserves the source meaning.
                // adocent-disable-next-line Structure.GenuineList"""
        }
    )
    void explainsCommentBreaksAfterAnAlreadyAttachedTable(String comments, @TempDir Path root) {
        String attached = FIRST + "+\n" + TABLE + LINE_BREAK;
        String before = attached + LINE_BREAK + comments + LINE_BREAK;
        List<Finding> findings = findings(root, before + SECOND);
        assertEquals(
            List.of(before.lines().count() + 1), findings.stream()
                .map(finding -> (long) finding.span().startLine()).toList()
        );
        assertTrue(
            findings.getFirst().message().contains(
                this.english(
                    "blank line before a '//' line comment caused the split", "pustego wiersza przed komentarzem '//'"
                )
            )
        );
        assertTrue(
            findings.getFirst().message().contains(
                this.english(
                    "remove that blank line to continue the list", "usuń ten pusty wiersz, aby kontynuować listę"
                )
            )
        );
        assertTrue(findings.getFirst().replacement().isEmpty());
        assertEquals(List.of(), findings(root, attached + comments + LINE_BREAK + SECOND));
    }

    @Test
    void reportsEachLaterGroupOnceRegardlessOfGapSize(@TempDir Path root) {
        String gap = LINE_BREAK + TABLE + "\n\n----\ncontent\n----\n\n";
        List<Finding> findings = findings(root, FIRST + gap + SECOND + gap + FIRST);
        assertEquals(
            List.of((FIRST + gap).lines().count() + 1, (FIRST + gap + SECOND + gap).lines().count() + 1),
            findings.stream().map(finding -> (long) finding.span().startLine()).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "// An ordinary comment.\n", "[[paragraphs]]\n[arabic]\n"})
    void acceptsMetadataBeforeTheSameNativeGroup(String metadata, @TempDir Path root) {
        assertEquals(List.of(), findings(root, OPENING + GAP + metadata + FIRST));
    }

    @Test
    void keepsSectionBoundariesAndTrailingBlocksIndependent(@TempDir Path root) {
        assertEquals(
            List.of(), findings(
                root, "== First\n\n" + FIRST + LINE_BREAK + TABLE
                    + "\n\n== Second\n\n" + OPENING + GAP + SECOND
            )
        );
        assertEquals(List.of(), findings(root, OPENING + GAP + TABLE));
    }

    private static Stream<String> blocks() {
        return Stream.of(
            TABLE, "image::gate.svg[Gate]", "[source,text]\n----\ncontent\n----",
            "....\ncontent\n....", "====\nAn example.\n====", "[quote]\n____\nA quotation.\n____"
        );
    }

    private List<Finding> findings(Path root, String body) {
        return new NumberedParagraphs().findings(new StructureWorkspace(root, this.language).parsed(body));
    }

    private String english(String english, String polish) {
        return Language.ENGLISH == this.language ? english : polish;
    }
}
