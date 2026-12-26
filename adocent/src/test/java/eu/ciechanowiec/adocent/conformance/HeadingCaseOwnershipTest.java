package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.english.EnglishChecks;
import eu.ciechanowiec.adocent.rule.polish.PolishChecks;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Heading case retains actual word order and dictionary-established names.
 */
class HeadingCaseOwnershipTest {

    private static final Vocabulary VOCABULARY = new Vocabulary(Set.of("lower Case Name"));

    @ParameterizedTest
    @ValueSource(
        strings = {"XML and JSON", "`token` and JSON", "lower Case Name and JSON", "*Ordinary* Heading",
            "link:https://example.test[Ordinary] Heading"}
    )
    void acceptsEnglishNamesAndNoninitialMinorWords(String heading, @TempDir Path root) {
        assertEquals(List.of(), rule(Language.ENGLISH).findings(parsed(root, heading, Language.ENGLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"XML and output", "ordinary Heading", "link:https://example.test[ordinary] Heading",
            "*ordinary* Heading", "[[topic]]ordinary Heading"}
    )
    void stillRejectsEnglishCommonCaseDefects(String heading, @TempDir Path root) {
        assertEquals(1, rule(Language.ENGLISH).findings(parsed(root, heading, Language.ENGLISH)).size());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"XML w dokumentach", "`token` w dokumentach", "Dokumenty Anny Nowak", "Dokumenty Jana Kowalskiego",
            "lower Case Name w dokumentach", "Dokumenty Quorin Zelvix", "Dokumenty urzędu",
            "link:https://example.test[Dokumenty] urzędu"}
    )
    void preservesPolishNamesAndTheirOriginalPosition(String heading, @TempDir Path root) {
        assertEquals(List.of(), rule(Language.POLISH).findings(parsed(root, heading, Language.POLISH)));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"dokumenty urzędu", "link:https://example.test[dokumenty] urzędu", "Dokumenty Urzędu",
            "XML Dokumenty urzędu", "[[topic]]dokumenty urzędu"}
    )
    void rejectsEstablishedPolishCommonCapitals(String heading, @TempDir Path root) {
        assertEquals(1, rule(Language.POLISH).findings(parsed(root, heading, Language.POLISH)).size());
    }

    private static BuiltInCheck rule(Language language) {
        List<BuiltInCheck> rules = language == Language.ENGLISH ? new EnglishChecks(VOCABULARY).all()
            : new PolishChecks(VOCABULARY).all();
        return rules.stream().filter(
            check -> check.id().name().equals(
                language == Language.ENGLISH
                    ? "HeadingTitleCase" : "HeadingSentenceCase"
            )
        ).findFirst().orElseThrow();
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String heading, Language language) {
        Path input = root.resolve("document.adoc");
        Files.writeString(input, "== " + heading + "\n\nText.");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.verified(input).orElseThrow(), language).parsed();
    }
}
