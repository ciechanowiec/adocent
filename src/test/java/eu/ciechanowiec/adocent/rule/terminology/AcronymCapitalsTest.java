package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A Polish document writes the acronyms of the tax and register identifiers without an expansion,
 * in capitals only. An acronym better known than its expansion needs none, but where the writer
 * expands it, the expansion takes the established form once in its scope, as any other does.
 *
 * <p>The Polish identifiers are no familiar acronyms of an English document, which expands them like
 * any other acronym, and an English word such as {@code vat} stays ordinary wording there.
 */
class AcronymCapitalsTest {

    private static final Acronyms RULE = new Acronyms(new Vocabulary(Set.of()));

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Firma podaje NIP, REGON, KRS i PESEL, a faktura wykazuje VAT.",
            "Wpisz numer NIP-u. Potem podaj NIP.",
            "Sklep nalicza VAT. Rejestr KRS jest jawny.\n\n== Dane\n\nPodaj PESEL."
        }
    )
    void acceptsTheCapitalsWithoutAnExpansionInPolish(String prose) {
        assertEquals(List.of(), this.raised(Language.POLISH, prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "Firma podaje Nip.|Napisz 'NIP' zamiast 'Nip'",
            "Firma podaje nip-u.|Napisz 'NIP' zamiast 'nip'",
            "Faktura wykazuje vat.|Napisz 'VAT' zamiast 'vat'",
            "Vat rośnie.|Napisz 'VAT' zamiast 'Vat'",
            "Firma podaje N.I.P. w umowie.|Napisz 'NIP' zamiast 'N.I.P.'",
            "Podaj Pesel i Regon.|Napisz 'PESEL' zamiast 'Pesel'",
            "Rejestr krs jest jawny.|Napisz 'KRS' zamiast 'krs'"
        }
    )
    void namesTheCapitalsForAnotherSpellingInPolish(String prose, String message) {
        assertEquals(message, this.raised(Language.POLISH, prose).getFirst().message());
    }

    @Test
    void reportsEachOtherSpellingOnce() {
        assertEquals(2, this.raised(Language.POLISH, "Podaj Pesel i Regon.").size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|Numer Identyfikacji Podatkowej (NIP) jest stały.",
            "POLISH|Krajowy Rejestr Sądowy (KRS) jest jawny.",
            "POLISH|Uwierzytelnianie wieloskładnikowe (MFA) wymaga drugiego składnika.",
            "ENGLISH|The Portable Document Format (PDF) is stable.",
            "ENGLISH|Each Uniform Resource Locator (URL) is stable.",
            "ENGLISH|Multi-factor authentication (MFA) requires a second factor."
        }
    )
    void acceptsTheExpansionOfAnAcronymThatNeedsNone(Language language, String prose) {
        assertEquals(List.of(), this.raised(language, prose));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', quoteCharacter = '"',
        value = {
            "POLISH|NIP (Numer Identyfikacji Podatkowej) jest stały.|Wprowadź 'NIP' w postaci "
                + "'Numer Identyfikacji Podatkowej (NIP)'",
            "POLISH|Numer Identyfikacji Podatkowej (NIP) jest stały. Numer Identyfikacji Podatkowej (NIP) "
                + "obowiązuje.|Skrótowiec 'NIP' rozwinięto już w wierszu 3; używaj samego skrótowca",
            "ENGLISH|The PDF (Portable Document Format) is stable.|Introduce 'PDF' as "
                + "'Portable Document Format (PDF)'",
            "ENGLISH|The Portable Document Format (PDF) is stable. The Portable Document Format (PDF) "
                + "renders.|'PDF' was already expanded at line 3; use the acronym alone"
        }
    )
    void holdsTheExpansionOfAnAcronymThatNeedsNoneToTheEstablishedForm(
        Language language, String prose, String message
    ) {
        assertEquals(List.of(message), this.raised(language, prose).stream().map(Finding::message).toList());
    }

    @Test
    void expandsThePolishIdentifiersInEnglish() {
        assertEquals(
            List.of(
                "'NIP' is used before the document expands it; write its full name followed by '(NIP)'"
            ), this.raised(Language.ENGLISH, "The NIP is fixed.").stream().map(Finding::message).toList()
        );
    }

    @Test
    void readsTheEnglishWordAsOrdinaryWording() {
        assertEquals(List.of(), this.raised(Language.ENGLISH, "The brewer filled the vat."));
    }

    @SneakyThrows
    private List<Finding> raised(Language language, String prose) {
        Path input = this.root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + prose + "\n");
        ProjectRepository repository = new ProjectRepository(this.root);
        return RULE.findings(new DocumentParse(repository, repository.required(input), language).parsed());
    }
}
