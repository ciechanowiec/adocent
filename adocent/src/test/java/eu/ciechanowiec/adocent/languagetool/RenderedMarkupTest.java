package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.document.wording.SpanText;
import eu.ciechanowiec.adocent.document.wording.WordedSpan;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Markup that LanguageTool reads as a reader is shown it. The marks of italics, of role spans and of
 * superscript or subscript inside a word are taken out, a character reference is read as the
 * character it codes, a link with empty brackets as its address, a letter with a separate accent as
 * one composed letter, and a reference to a section as one name. An attribute reference for a
 * character and a replacement are read as what they render, the backtick of a quotation mark or an
 * apostrophe is taken out, and a link closes at its own bracket after a role span in its words. The words inside the
 * markup are
 * still checked, and a finding is still placed at the column the author wrote it at.
 */
class RenderedMarkupTest {

    private static final String SEPARATOR = " / ";

    private static final String BREAK = "\\n";

    private static final String ELLIPSIS = "{dots}";

    private static final int ELLIPSIS_CHARACTER = 0x2026;

    private static final String POLISH = "pl";

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            en|. _Remember! You pay wherever you live._|Remember! / You pay wherever you live.
            pl|. _Pamiętaj! Płacisz, gdziekolwiek mieszkasz._|Pamiętaj! / Płacisz, gdziekolwiek mieszkasz.
            en|It says: _Keep calm. Call for help._ Wait.|It says: Keep calm. / Call for help. Wait.
            pl|Mówi: _Zachowaj spokój. Wezwij pomoc._ Czekaj.|Mówi: Zachowaj spokój. / Wezwij pomoc. Czekaj.
            en|Children e__ach year__ get it.|Children each year get it.
            pl|Dzieci p__o ukończeniu__ roku.|Dzieci po ukończeniu roku.
            en|So [.underline]#_not every_# office accepts it.|So not every office accepts it.
            pl|Więc [.underline]#_nie każda_# przychodnia go przyjmuje.|Więc nie każda przychodnia go przyjmuje.
            en|Data [.line-through]##do not## include notes.|Data do not include notes.
            pl|Dane [.line-through]##nie obejmują## notatek.|Dane nie obejmują notatek.
            en|For _people over [.underline]#nine years#_ of age.|For people over nine years of age.
            pl|Dla _osób po [.underline]#dziewiątym roku#_ życia.|Dla osób po dziewiątym roku życia.
            en|The word _link:https://example.org/m[Vulcan^]_ names a god.|The word Vulcan names a god.
            pl|Słowo _link:https://example.org/m[Wulkan^]_ oznacza boga.|Słowo Wulkan oznacza boga.
            en|See https://example.org/f[Reports&#44; notices^] today.|See Reports, notices today.
            pl|Zobacz https://example.org/f[Raporty&#x2C; listy^] dziś.|Zobacz Raporty, listy dziś.
            en|Register at https://example.org[^]; then return.|Register at https://example.org; then return.
            pl|Zapisz się na link:https://example.org[]; potem wróć.|Zapisz się na https://example.org; potem wróć.
            en|The L^A^T~E~X system and H~2~O are names.|The LATEX system and H2O are names.
            pl|System L^A^T~E~X i wzór H~2~O to nazwy.|System LATEX i wzór H2O to nazwy.
            en|The 800{plus} plan and C{plus}{plus} code differ.|The 800+ plan and C++ code differ.
            pl|Program 800{plus} i język C{plus}{plus} się różnią.|Program 800+ i język C++ się różnią.
            en|Mac OS(R) X and FreeBSD(TM) differ.|Mac OS® X and FreeBSD™ differ.
            pl|Systemy Mac OS(R) X i FreeBSD(TM) się różnią.|Systemy Mac OS® X i FreeBSD™ się różnią.
            en|Copyright (C) 2024, ISBN:{nbsp}978, A{empty}B... apply.|Copyright © 2024, ISBN: 978, AB{dots} apply.
            pl|Prawa (C) 2024, ISBN:{nbsp}978, A{empty}B... obowiązują.|Prawa © 2024, ISBN: 978, AB{dots} obowiązują.
            en|Notify https://example.org[the [.abbr]#Acas# office^] today.|Notify the Acas office today.
            pl|Powiadom https://example.org[biuro [.abbr]#Acas#^] dziś.|Powiadom biuro Acas dziś.
            en|The patients`' views are "`white`" in `code`.|The patients' views are "white" in `code`.
            pl|Poradnik Patients`' Guide jest '`biały`' w `kodzie`.|Poradnik Patients' Guide jest 'biały' w `kodzie`.
            """
    )
    void showsTheWordsBetweenTheMarks(String language, String source, String shown, @TempDir Path root) {
        assertEquals(shown.replace(ELLIPSIS, Character.toString(ELLIPSIS_CHARACTER)), shown(root, language, source));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|. _Remember! You pay wherever you live.
            pl|. _Pamiętaj! Płacisz, gdziekolwiek mieszkasz.
            en|Set the field\\_name_ value.
            pl|Ustaw pole \\_nazwa_ teraz.
            en|Write #hash# and [.underline] marks.
            pl|Wpisz #krzyżyk# i znaczniki [.underline].
            en|Raise 2 ^ 3 ^ here and use the path /~alpha/~beta.
            pl|Podnieś 2 ^ 3 ^ tutaj i użyj ścieżki /~alfa/~beta.
            en|The ampersand &amp; stays named.
            pl|Znak &amp; zostaje nazwany.
            en|The gap &#32; stays coded.
            pl|Odstęp &#32; zostaje zakodowany.
            en|Type \\(TM) and \\{plus} or {product} as written.
            pl|Wpisz \\(TM) oraz \\{plus} lub {produkt} dosłownie.
            """
    )
    void leavesMarksThatFormatNothingAsWritten(String language, String source, @TempDir Path root) {
        assertEquals(source.replaceFirst("^\\. ", ""), shown(root, language, source).replace(SEPARATOR, " "));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|[[prepare]]\\n== What You Need\\n\\nThe details are in xref:#prepare[] now.|The details are in Qref now.
            pl|[[miec]]\\n== Co musisz mieć\\n\\nSzczegóły są w sekcji xref:#miec[].|Szczegóły są w sekcji Qref.
            en|Read the [[lease,lease policy]]rules and the xref:#lease[] now.|Read the rules and the lease policy now.
            pl|Czytaj [[umowa,zasady umowy]]reguły oraz xref:#umowa[] teraz.|Czytaj reguły oraz zasady umowy teraz.
            """
    )
    void readsAReferenceToASectionAsOneName(String language, String source, String shown, @TempDir Path root) {
        String written = source.replace(BREAK, "\n");
        assertEquals(shown, shown(root, language, written).lines().reduce((_, last) -> last).orElseThrow());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        quoteCharacter = '~',
        textBlock = """
            en|. _Remember! You pay wherevr you live._|wherevr
            pl|. _Pamiętaj! Płacisz, gdziekolwiek mieszkaszz._|mieszkaszz
            en|So [.underline]#_not evrey_# office accepts it.|evrey
            pl|Więc [.underline]#_nie kaźda_# przychodnia go przyjmuje.|kaźda
            en|Children e__ach yeer__ get it.|yeer
            pl|Dzieci p__o ukończenu__ roku.|ukończenu
            en|See https://example.org/f[Reprots&#44; notices^] today.|Reprots
            pl|Zobacz https://example.org/f[Raprty&#44; listy^] dziś.|Raprty
            en|Notify https://example.org[the [.abbr]#NATO# offise^] today.|offise
            pl|Powiadom https://example.org[biuro [.abbr]#NATO# urzendu^] dziś.|urzendu
            en|The patients`' views are recieved in `code`.|recieved
            pl|Raport NATO`' jest otrzymny w `kodzie`.|otrzymny
            """
    )
    void stillChecksTheWordsInsideTheMarkup(String language, String source, String word, @TempDir Path root) {
        List<LanguageToolFinding> raised = raised(root, language, source, spelling(language));
        assertEquals(1, raised.size());
        assertEquals(source.indexOf(word) + 1, raised.getFirst().finding().span().startColumn());
        assertEquals(source.indexOf(word) + word.length(), raised.getFirst().finding().span().endColumn());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|The reports (NOP)&#44;the notices arrive.|COMMA_PARENTHESIS_WHITESPACE
            pl|Raporty (NOP)&#44;zgłoszenia i listy przychodzą.|COMMA_PARENTHESIS_WHITESPACE
            en|The 800{plus},plan runs today.|COMMA_PARENTHESIS_WHITESPACE
            pl|Program 800{plus},rodzina trwa dziś.|COMMA_PARENTHESIS_WHITESPACE
            pl|Program Rodzina 800(plus) trwa.|BRAK_SPACJI_NAWIAS
            """
    )
    void keepsAFaultTheMarkupDoesNotExplain(String language, String source, String rule, @TempDir Path root) {
        assertEquals(1, raised(root, language, source, rule).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|. _Remember! You pay wherever you live._|MORFOLOGIK_RULE_EN_US
            pl|. _Pamiętaj! Płacisz, gdziekolwiek mieszkasz._|MORFOLOGIK_RULE_PL_PL
            en|. _Keep calm! There are two kinds of signals:_|COMMA_PARENTHESIS_WHITESPACE
            pl|. _Zapamiętaj! W Polsce są dwa rodzaje sygnałów:_|BRAK_SPACJI
            en|So [.underline]#_not every_# office accepts it.|COMMA_PARENTHESIS_WHITESPACE
            pl|Więc [.underline]#_nie do każdej_# przychodni zapiszesz się.|BRAK_SPACJI
            en|So [.underline]#_not every_# office accepts it.|MORFOLOGIK_RULE_EN_US
            pl|Więc [.underline]#_nie do każdej_# przychodni zapiszesz się.|MORFOLOGIK_RULE_PL_PL
            en|Children e__xample__ files exist.|MORFOLOGIK_RULE_EN_US
            pl|Dzieci p__o ukończeniu__ roku.|MORFOLOGIK_RULE_PL_PL
            en|See https://example.org/f[Reports (NOP)&#44; notices^] today.|COMMA_PARENTHESIS_WHITESPACE
            pl|Zobacz https://example.org/f[Raporty (NOP)&#44; listy^] dziś.|BRAK_SPACJI
            en|Visit https://example.org[^], then sign in.|COMMA_PARENTHESIS_WHITESPACE
            pl|Zapisz się na https://example.org[^], a potem wróć.|COMMA_PARENTHESIS_WHITESPACE
            en|Register at https://example.org[^];|COMMA_PARENTHESIS_WHITESPACE
            pl|Zapisz się na stronie https://example.org[^];|ZBEDNA_SPACJA_PRZED
            en|The L^A^T~E~X system and the old editors differ.|NON_STANDARD_WORD
            pl|System L^A^T~E~X w obecnych czasach ma wiele edytorów.|SKROTY_Z_KROPKA
            en|The L^A^T~E~X system and H~2~SO~4~ are names.|MORFOLOGIK_RULE_EN_US
            pl|System L^A^T~E~X i wzór H~2~SO~4~ to nazwy.|MORFOLOGIK_RULE_PL_PL
            pl|Program "Rodzina 800{plus}" trwa.|BRAK_SPACJI_NAWIAS
            en|Mac OS(R) X and FreeBSD(TM) differ.|TRADEMARK
            en|Mac OS(R) X and FreeBSD(TM) differ.|R_SYMBOL
            pl|System Mac OS(R) X działa.|SYMBOL_ZNAKU_TOWAROWEGO_ZASTRZEONEGO
            en|Notify https://example.org[the [.abbr]#Acas# office^] today.|EN_UNPAIRED_BRACKETS
            pl|Powiadom https://example.org[biuro [.abbr]#Acas#^] dziś.|PL_UNPAIRED_BRACKETS
            """
    )
    void raisesNothingAboutTheMarkup(String language, String source, String rule, @TempDir Path root) {
        assertEquals(List.of(), raised(root, language, source, rule));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|Note the naïve rule.|rule
            pl|Szósty przypadek wśród nowotworów.|przypadek
            """
    )
    void readsALetterAndItsSeparateAccentAsOneLetter(
        String language, String composed, String word, @TempDir Path root
    ) {
        String misspelled = word + word.charAt(word.length() - 1);
        String decomposed = Normalizer.normalize(composed, Normalizer.Form.NFD);
        assertEquals(List.of(), raised(root, language, decomposed, spelling(language)));
        assertEquals(1, raised(root, language, decomposed.replace(word, misspelled), spelling(language)).size());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        textBlock = """
            en|[[intro]]\\n== Overview\\n\\nRead an xref:#intro[] first.|EN_A_VS_AN
            pl|[[miec]]\\n== Co musisz mieć\\n\\nSzczegóły znajdziesz w sekcji xref:#miec[].|ZDANIA_ZLOZONE
            en|[[prepare]]\\n== What You Need\\n\\nAs xref:#prepare[] explains, you need photos.|MORFOLOGIK_RULE_EN_US
            pl|[[miec]]\\n== Co musisz mieć\\n\\nPrzeczytaj xref:#miec[], zanim złożysz wniosek.|ZDANIA_ZLOZONE
            """
    )
    void raisesNothingAboutTheNameASectionIsReadAs(String language, String source, String rule, @TempDir Path root) {
        assertEquals(List.of(), raised(root, language, source.replace(BREAK, "\n"), rule));
    }

    private static String spelling(String language) {
        return POLISH.equals(language) ? "MORFOLOGIK_RULE_PL_PL" : "MORFOLOGIK_RULE_EN_US";
    }

    private static List<LanguageToolFinding> raised(Path root, String language, String source, String rule) {
        ParsedDocument parsed = parsed(root, language, source);
        return new LanguageToolCheck(parsed, new Vocabulary(Set.of())).raised().stream()
            .filter(finding -> rule.equals(finding.rule().name()))
            .toList();
    }

    private static String shown(Path root, String language, String source) {
        ParsedDocument parsed = parsed(root, language, source);
        WordedSpan wording = WordedSpan.of(parsed);
        SentenceReadings readings = new SentenceReadings(
            new SpanText(parsed.document().source()), wording, wording,
            AnchorText.of(parsed.document(), SectionName.NAME)
        );
        return parsed.document().body().paragraphs().stream()
            .map(paragraph -> shown(readings, CheckedProse.of(paragraph)))
            .collect(Collectors.joining("\n"));
    }

    private static String shown(SentenceReadings readings, CheckedProse prose) {
        return readings.namings(prose).stream().map(ReferenceNaming::shown).collect(Collectors.joining(SEPARATOR));
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path root, String language, String source) {
        boolean polish = POLISH.equals(language);
        Path input = root.resolve(polish ? "document.pl.adoc" : "README.adoc");
        Files.writeString(input, (polish ? "= Terminy\n\n" : "= Terms\n\n") + source + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        Language parsedAs = polish ? Language.POLISH : Language.ENGLISH;
        return new DocumentParse(repository, repository.required(input), parsedAs).parsed();
    }
}
