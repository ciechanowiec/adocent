package eu.ciechanowiec.adocent.rule.english;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DeclaredSpellingTest {

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final String NAME = "Regional Colour Council";

    private static final Vocabulary NAMED = new Vocabulary(Set.of(NAME));

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"shadcn/ui", "Zzzxqq/widget", "Zzzxqq.widget", "Zzzxqq-widget"})
    void protectsOnlyComponentsOfTheCompleteDeclaredPunctuatedName(String name) {
        String text = "The " + name + " library runs.";
        assertEquals(List.of(), this.spelling(text, new Vocabulary(Set.of(name))));
        assertFalse(this.spelling(text, new Vocabulary(Set.of())).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ui", "shadcn", "Shadcn/ui", "shadcn/uix", "prefix/shadcn/ui", "shadcn/ui-extra"})
    void keepsIsolatedComponentsAndOtherNamesChecked(String text) {
        assertFalse(this.spelling("The " + text + " library runs.", new Vocabulary(Set.of("shadcn/ui"))).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Regional Colour Council", "_Regional Colour Council_ (RCC)",
            "_Regional Colour Council (RCC)_", "__Regional Colour Council (RCC)__",
            "_new Regional Colour Council (RCC)_", "Regional Colour Council-led team",
            "_Regional Colour Council-led team_"
        }
    )
    void protectsDeclaredNamesInsideLongerItalicSpansInBothSpellingChecks(String text) {
        ParsedDocument parsed = this.parsed("The " + text + " reviews the report.");
        assertEquals(List.of(), spelling(parsed, NAMED));
        assertEquals(
            List.of(), new EnglishChecks(NAMED).all().stream()
                .filter(check -> "AmericanSpelling".equals(check.id().name()))
                .flatMap(check -> check.findings(parsed).stream()).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"Northern Metre Gauge Trust", "Riverside Theatre Company", "Coastal Fibre Works"})
    void protectsMeasureSpellingsInsideADeclaredNameAndReportsThemOutsideIt(String name) {
        Vocabulary named = new Vocabulary(Set.of(name));
        assertEquals(0, americanSpelling(this.parsed("The " + name + " reviews the report."), named));
        assertEquals(1, americanSpelling(this.parsed("The " + name.toLowerCase(Locale.ROOT) + " is open."), named));
    }

    @Test
    void retainsOrdinaryBritishSpellingBesideTheProtectedName() {
        String text = "The _Regional Colour Council (RCC)_ reviews the colour chart.";
        ParsedDocument parsed = this.parsed(text);
        List<LanguageToolFinding> spelling = spelling(parsed, NAMED);
        assertEquals(1, spelling.size());
        assertEquals(text.indexOf("colour") + 1, spelling.getFirst().finding().span().startColumn());
        assertEquals(
            1, new EnglishChecks(NAMED).all().stream()
                .filter(check -> "AmericanSpelling".equals(check.id().name()))
                .mapToLong(check -> check.findings(parsed).size()).sum()
        );
    }

    private static long americanSpelling(ParsedDocument parsed, Vocabulary vocabulary) {
        return new EnglishChecks(vocabulary).all().stream()
            .filter(check -> "AmericanSpelling".equals(check.id().name()))
            .mapToLong(check -> check.findings(parsed).size()).sum();
    }

    private List<LanguageToolFinding> spelling(String prose, Vocabulary vocabulary) {
        return spelling(this.parsed(prose), vocabulary);
    }

    private static List<LanguageToolFinding> spelling(ParsedDocument parsed, Vocabulary vocabulary) {
        return new LanguageToolCheck(parsed, vocabulary).raised().stream()
            .filter(finding -> finding.rule().equals(SPELLING)).toList();
    }

    @SneakyThrows
    private ParsedDocument parsed(String prose) {
        Path input = this.root.resolve("README.adoc");
        Files.writeString(input, "= Title\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
