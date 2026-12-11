package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
 * A country, a currency code, or the web that every reader knows by its acronym needs no expansion,
 * while a longer token that merely begins with such an acronym, or one only specialists know, still
 * does.
 */
@ParameterizedClass
@EnumSource(Language.class)
class WellKnownAcronymTest {

    private final Language language;

    @TempDir
    private Path root;

    WellKnownAcronymTest(Language language) {
        this.language = language;
    }

    @Test
    void acceptsACountry() {
        assertEquals(
            List.of(), this.raised(this.of("The volcano stands in the USA.", "Wulkan leży w USA."))
        );
    }

    @Test
    void acceptsTheWebInAnAddress() {
        assertEquals(
            List.of(), this.raised(this.of("Each WWW address opens the archive.", "Każdy adres WWW otwiera archiwum."))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"USD", "GBP", "EUR", "PLN"})
    void acceptsACurrencyCodeAfterAnAmount(String code) {
        assertEquals(
            List.of(), this.raised(this.of("The fee is 40 %s.", "Opłata wynosi 40 %s.").formatted(code))
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"== PLN", "* PLN", "|===\n|PLN |PLN\n|===", ".PLN\n====\nPLN\n====", "PLN", "*PLN*"}
    )
    void acceptsThePolishCurrencyCodeWithoutAnAmountOrExpansion(String body) {
        assertEquals(List.of(), this.raised(body));
    }

    @Test
    void stillRequiresAnExpansionBesideTheFamiliarPolishCurrencyCode() {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, this.language, "QZR", "QZR")
            ),
            this.raised(this.of("The QZR accepts PLN.", "Biuro QZR przyjmuje PLN."))
        );
    }

    @Test
    void acceptsTheTwoLetterOrganizations() {
        assertEquals(
            List.of(),
            this.raised(this.of("The EU and the UN sign the treaty.", "Skróty EU i UN oznaczają dwie organizacje."))
        );
    }

    @Test
    void acceptsAnInflectedOrPluralForm() {
        assertEquals(
            List.of(), this.raised(this.of("Both accounts hold USDs.", "Oba konta przechowują kwoty w USD-ach."))
        );
    }

    @Test
    void reportsASpecialistAcronymBesideWellKnownOnes() {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, this.language, "QZR", "QZR")
            ),
            this.raised(this.of("The QZR office in the USA pays 40 USD.", "Biuro QZR w USA płaci 40 USD."))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"USDC", "UNHCR", "USAF", "GBPS", "EURX", "PLNX"})
    void reportsALongerTokenThatBeginsWithAWellKnownAcronym(String token) {
        assertEquals(
            List.of(
                WordingCatalog.carried().formatted(TerminologyMessage.ACRONYM_UNEXPANDED, this.language, token, token)
            ),
            this.raised(this.of("The office accepts %s.", "Biuro przyjmuje %s.").formatted(token))
        );
    }

    @Test
    void acceptsAWellKnownAcronymOnceTheSpecialistOneIsExpanded() {
        assertEquals(
            List.of(),
            this.raised(
                this.of(
                    "The Quarterly Zone Registry (QZR) in the USA pays 40 USD. The QZR answers.",
                    "Quarterly Zone Registry (QZR) w USA płaci 40 USD. QZR odpowiada."
                )
            )
        );
    }

    private String of(String english, String polish) {
        return this.language == Language.POLISH ? polish : english;
    }

    @SneakyThrows
    private List<String> raised(String body) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return new Acronyms(new Vocabulary(Set.of())).findings(
            new DocumentParse(repository, repository.required(input), this.language).parsed()
        ).stream().map(Finding::message).toList();
    }
}
