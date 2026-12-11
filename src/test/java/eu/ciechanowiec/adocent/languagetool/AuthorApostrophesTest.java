package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Apostrophe consistency inside author wording and outside it.
 */
class AuthorApostrophesTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "EN_CONSISTENT_APOS");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final int TYPOGRAPHIC_APOSTROPHE = 0x2019;

    @Test
    void ignoresATypographicApostropheInsideACitationFootnote(@TempDir Path workspace) {
        String prose = "The vendor doesn't change it.footnote:evidence[The source says it doesn%st change it.]"
            .formatted(typographic());
        assertEquals(0, findings(workspace, prose));
    }

    /*
     * A footnote never reaches the engine at all, while a monospaced span does and is masked out of
     * the author wording afterwards. The second is therefore what asks this rule the question the
     * specification puts to it: whether the author's own wording carries both styles.
     */
    @Test
    void ignoresATypographicApostropheInsideMonospacedText(@TempDir Path workspace) {
        String prose = "The vendor doesn't change it, and the log reads `it doesn%st change`."
            .formatted(typographic());
        assertEquals(0, findings(workspace, prose));
    }

    @Test
    void raisesBothStylesWhenAuthorWordingMixesThem(@TempDir Path workspace) {
        String prose = "The vendor doesn't change it because it isn%st ready."
            .formatted(typographic());
        assertEquals(2, findings(workspace, prose));
    }

    private static long findings(Path workspace, String prose) {
        return new LanguageToolCheck(parsed(workspace, "= Title%n%n" + prose), NOTHING)
            .raised()
            .stream()
            .filter(finding -> RULE.equals(finding.rule()))
            .count();
    }

    private static String typographic() {
        return new String(Character.toChars(TYPOGRAPHIC_APOSTROPHE));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
