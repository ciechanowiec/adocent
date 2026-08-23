package eu.ciechanowiec.adocent.host;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/*
 * The initialization resources are the authority on the controlled files, so these tests read the
 * real resources out of the built classes rather than a copy made for the occasion.
 */
class InitializationResourceTest {

    private static final int BUILT_IN_RULES = 145;

    private static final Pattern RULE_IDENTIFIER = Pattern.compile("\\s*\"[A-Z][A-Za-z]*\\.[A-Z][A-Za-z]*\",?");

    @Test
    @SneakyThrows
    void carriesEveryResourceTheLayoutNames(@TempDir Path workspace) {
        ProjectLayout layout = new ProjectLayout();
        List<String> named = Stream.concat(layout.controlledFiles().stream(), layout.initializedFiles().stream())
            .toList();
        assertTrue(named.stream().allMatch(relative -> copyable(relative, workspace)));
        assertEquals(8, named.size());
    }

    @Test
    @SneakyThrows
    void reportsAMissingResourceRatherThanWritingNothing(@TempDir Path workspace) {
        InitializationResource absent = new InitializationResource("no/such/resource.txt");
        Path target = workspace.resolve("target.txt");
        assertThrows(FailedRunException.class, () -> absent.copiedTo(target));
    }

    @Test
    @SneakyThrows
    void reportsAFailedWriteRatherThanLeavingAPartialFile(@TempDir Path workspace) {
        InitializationResource resource = new InitializationResource(".adocent/adocent.yaml");
        Path unreachable = workspace.resolve("absent").resolve("adocent.yaml");
        assertThrows(UncheckedIOException.class, () -> resource.copiedTo(unreachable));
        assertFalse(Files.exists(unreachable));
    }

    @Test
    @SneakyThrows
    void doesNotMatchAPathThatIsNotARegularFile(@TempDir Path workspace) {
        assertFalse(new InitializationResource(".adocent/vocabulary.txt").matches(workspace));
    }

    @Test
    @SneakyThrows
    void matchesOnlyTheBytesItWrote(@TempDir Path workspace) {
        InitializationResource resource = new InitializationResource(".adocent/adocent.yaml");
        Path target = workspace.resolve("adocent.yaml");
        resource.copiedTo(target);
        assertTrue(resource.matches(target));
        Files.writeString(target, "document: {}\n");
        assertFalse(resource.matches(target));
    }

    @Test
    @SneakyThrows
    void writesTheDefaultConfigurationWithTheFourFragmentsAndAnEmptyRulesMapping(
        @TempDir Path workspace
    ) {
        Path target = workspace.resolve("adocent.yaml");
        new InitializationResource(".adocent/adocent.yaml").copiedTo(target);
        String written = Files.readString(target);
        assertTrue(written.startsWith("document:\n"));
        assertTrue(written.contains("\n  header: |-\n"));
        assertTrue(written.contains("\n  htmlPreamble: |-\n"));
        assertTrue(written.contains("\n  about: |-\n"));
        assertTrue(written.contains("\n  htmlFooter: |-\n"));
        assertTrue(written.contains("\nrules: {}\n"));
        assertFalse(written.contains("defaultLanguage"));
        assertFalse(written.contains("languages:"));
        assertFalse(written.contains("convert:"));
    }

    @Test
    @SneakyThrows
    void carriesTheSchemaWithOneHundredAndFortyFiveBuiltInRuleIdentifiers(@TempDir Path workspace) {
        Path target = workspace.resolve("adocent.schema.json");
        new InitializationResource(".adocent/adocent.schema.json").copiedTo(target);
        String written = Files.readString(target);
        long declared = written.lines().filter(InitializationResourceTest::isRuleIdentifier).count();
        assertEquals(BUILT_IN_RULES, declared);
    }

    private static boolean isRuleIdentifier(CharSequence line) {
        return RULE_IDENTIFIER.matcher(line).matches();
    }

    private static boolean copyable(String relative, Path workspace) {
        Path target = workspace.resolve(relative.replace('/', '-'));
        new InitializationResource(relative).copiedTo(target);
        return new InitializationResource(relative).matches(target);
    }
}
