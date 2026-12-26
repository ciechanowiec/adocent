package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.rule.wording.AcronymExpansions;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Synthetic foreign-language introductions keep their source positions and their native prose scope.
 */
@ParameterizedClass
@EnumSource(Language.class)
class LanguageAcronymTest {

    private static final String OPEN_ACRONYM = " (";

    private static final String ITALIC = "_";

    private static final Vocabulary NONE = new Vocabulary(Set.of());

    private final Language language;

    @TempDir
    private Path root;

    LanguageAcronymTest(Language language) {
        this.language = language;
    }

    @ParameterizedTest
    @ValueSource(strings = {ITALIC, "__", "#", "##", "*", "**"})
    void acceptsAnExpansionWithItsAcronymOutsideTheLanguageSpan(String delimiter) {
        String body = this.lead() + this.marked(this.expansion(), delimiter) + OPEN_ACRONYM + this.acronym() + "). "
            + this
                .use();
        ParsedDocument parsed = this.parsed(body);
        assertEquals(List.of(), new Acronyms(NONE).findings(parsed));
        assertTrue(AcronymExpansions.of(parsed).contains(this.acronym()));
    }

    @ParameterizedTest
    @ValueSource(strings = {ITALIC, "__", "#", "##", "*", "**"})
    void acceptsAnIntroductionWhollyInsideTheLanguageSpan(String delimiter) {
        String body = this.lead() + this.marked(this.expansion() + OPEN_ACRONYM + this.acronym() + ")", delimiter)
            + ". " + this.use();
        assertEquals(List.of(), this.findings(body));
    }

    @Test
    void acceptsAnExpansionAcrossAdjacentSpansAndAWrappedAcronym() {
        List<String> words = List.of(this.expansion().split(" "));
        String body = this.lead() + this.marked(words.getFirst() + " " + words.get(1), ITALIC)
            + " " + this.marked(words.getLast(), "#") + "\n(" + this.acronym() + "). " + this.use();
        assertEquals(List.of(), this.findings(body));
    }

    @Test
    void leavesOrdinaryGrammarWordingMasked() {
        ParsedDocument parsed = this.parsed(
            this.lead() + this.marked(this.expansion(), ITALIC) + OPEN_ACRONYM + this.acronym() + ")."
        );
        String ordinary = new AuthorWording(parsed).text();
        String expanded = new AuthorWording(parsed).maskedAcrossInlineLanguages().text();
        assertEquals(ordinary.length(), expanded.length());
        assertFalse(ordinary.contains(this.expansion()));
        assertEquals(parsed.document().source().text().indexOf(this.expansion()), expanded.indexOf(this.expansion()));
    }

    @Test
    void preservesWrongInitialsAndEarlierUses() {
        String wrong = this.lead() + this.marked("other ordinary words", ITALIC) + OPEN_ACRONYM + this.acronym() + "). "
            + this
                .use();
        assertEquals(2, this.findings(wrong).size());
        String before = this.use() + " " + this.lead() + this.marked(this.expansion(), ITALIC)
            + OPEN_ACRONYM + this.acronym() + "). " + this.use();
        List<Finding> findings = this.findings(before);
        assertEquals(1, findings.size());
        assertEquals(3, findings.getFirst().span().startLine());
        assertEquals(1, findings.getFirst().span().startColumn());
    }

    @Test
    void resetsIntroductionsAtTheNextTopLevelSection() {
        String body = this.lead() + this.marked(this.expansion(), ITALIC) + OPEN_ACRONYM + this.acronym() + ")."
            + "\n\n== Next\n\n" + this.use();
        List<Finding> findings = this.findings(body);
        assertEquals(1, findings.size());
        assertEquals(7, findings.getFirst().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n\n", "\n\n* ", "\n\n=== "})
    void doesNotJoinDifferentProseOwners(String separator) {
        String body = this.lead() + this.marked(this.expansion(), ITALIC) + separator + "(" + this.acronym() + ").";
        assertEquals(1, this.findings(body).size());
    }

    @Test
    void doesNotJoinDifferentTableCells() {
        String body = "|===\n|" + this.marked(this.expansion(), ITALIC) + " |(" + this.acronym() + ")\n|===\n\n" + this
            .use();
        assertEquals(2, this.findings(body).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "// %s\n\n", ":sample: %s\n\n", "The label is `%s`.\n\n",
            "[source,text]\n----\n%s\n----\n\n", "[quote]\n____\n%s\n____\n\n"
        }
    )
    void protectsCommentsAttributesCodeAndQuotes(String wrapper) {
        String definition = this.marked(this.expansion(), ITALIC) + OPEN_ACRONYM + this.acronym() + ")";
        String body = wrapper.formatted(definition) + this.use();
        assertEquals(1, this.findings(body).size());
    }

    @Test
    void protectsFootnotePayloads() {
        String definition = this.marked(this.expansion(), ITALIC).replace("]", "\\]") + OPEN_ACRONYM + this.acronym()
            + ")";
        assertEquals(1, this.findings("A note.footnote:note[" + definition + ".]\n\n" + this.use()).size());
    }

    @Test
    void protectsCodeInsideAnOtherwiseReadableLanguageSpan() {
        List<String> words = List.of(this.expansion().split(" "));
        String definition = words.getFirst() + " `" + words.get(1) + "` " + words.getLast();
        String body = this.lead() + this.marked(definition, "#") + OPEN_ACRONYM + this.acronym() + "). " + this.use();
        assertEquals(2, this.findings(body).size());
    }

    @Test
    @SneakyThrows
    void retainsIncludedFileLocations() {
        String body = this.lead() + this.marked(this.expansion(), ITALIC) + OPEN_ACRONYM + this.acronym() + ")."
            + "\n\n== Next\n\n" + this.use();
        Files.writeString(this.root.resolve("part.adoc"), body);
        List<Finding> findings = this.findings("include::part.adoc[]");
        assertEquals(1, findings.size());
        assertEquals(Path.of("part.adoc"), findings.getFirst().span().path());
        assertEquals(5, findings.getFirst().span().startLine());
    }

    @Test
    void sharesTheIntroductionWithSpellingChecks() {
        ParsedDocument parsed = this.parsed(
            this.lead() + this.marked(this.expansion(), ITALIC)
                + OPEN_ACRONYM + this.acronym() + "). " + this.use()
        );
        assertTrue(
            new LanguageToolCheck(parsed, NONE).raised().stream()
                .noneMatch(finding -> finding.rule().toString().startsWith("LanguageTool.MORFOLOGIK_RULE_"))
        );
    }

    private String expansion() {
        return this.language == Language.ENGLISH ? "cichy fioletowo-zielony sterownik"
            : "quiet violet-light controller";
    }

    private String acronym() {
        return this.language == Language.ENGLISH ? "CFZS" : "QVLC";
    }

    private String lead() {
        return this.language == Language.ENGLISH ? "The label is " : "Etykieta to ";
    }

    private String use() {
        return this.acronym() + (this.language == Language.ENGLISH ? " works." : " działa.");
    }

    private String marked(String content, String delimiter) {
        String code = this.language == Language.ENGLISH ? "pl" : "en";
        return "[.lang-" + code + "]" + delimiter + content + delimiter;
    }

    private List<Finding> findings(String body) {
        return new Acronyms(NONE).findings(this.parsed(body));
    }

    @SneakyThrows
    private ParsedDocument parsed(String body) {
        Path input = this.root.resolve("notes.adoc");
        String title = this.language == Language.ENGLISH ? "Notes" : "Notatki";
        Files.writeString(input, "= " + title + "\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new DocumentParse(repository, repository.required(input), this.language).parsed();
    }
}
