package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.markup.MarkupChecks;
import eu.ciechanowiec.adocent.rule.prose.ProseChecks;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import lombok.SneakyThrows;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The exact title of a work cited in an ordinary footnote keeps its characters, while the author's
 * own wording around it, and italics or quotations inside a sentence, are still checked.
 *
 * <p>Each fixture writes {@code ~} for an en dash, which the checks then report or skip.
 */
class CitedTitleCharactersTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String DASH = Character.toString(0x2013);

    private static final char PLACEHOLDER = '~';

    static Stream<Arguments> skippedTitles() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH,
                "Fraud grew.footnote:[link:https://example.org/case[_Growth ~ Fraud ~ Case 3_^] "
                    + "[online\\], example.org [accessed 2024-01-02\\].]"
            ),
            Arguments.of(
                Language.POLISH,
                "Oszustw przybyło.footnote:[link:https://example.org/case[_Wzrost ~ oszustwa ~ przypadek 3_^] "
                    + "[online\\], example.org [dostęp 2024-01-02\\].]"
            ),
            Arguments.of(Language.ENGLISH, "Prices rose.footnote:[A. Author: _Prices; a guide_. Boston: Press, 2009.]"),
            Arguments.of(
                Language.POLISH, "Ceny wzrosły.footnote:[A. Autor: _Ceny; przewodnik_. Warszawa: Wydawnictwo, 2009.]"
            ),
            Arguments.of(
                Language.ENGLISH,
                "Losses fell.footnote:[See Agency (AG), _Older Consumers, 2023~2024_ (Boston: AG, October 2024).]"
            ),
            Arguments.of(
                Language.POLISH,
                "Straty spadły.footnote:[Zob. Urząd (UR), _Starsi konsumenci, 2023~2024_ (Warszawa: UR, 2024).]"
            ),
            Arguments.of(
                Language.ENGLISH, "Cases rose.footnote:[A. Author, \"`Growth ~ Fraud`\", \"Health ~ Notes\", 2020.]"
            ),
            Arguments.of(
                Language.POLISH,
                "Zachorowań przybyło.footnote:[A. Autor, \"`Wzrost ~ zachorowań`\", \"Zdrowie ~ Notatki\", 2020.]"
            ),
            Arguments.of(Language.ENGLISH, "Rates rose.footnote:[Agency, _Rates ~ Annual Report_]"),
            Arguments.of(Language.POLISH, "Stopy wzrosły.footnote:[Urząd, _Stopy ~ raport roczny_]"),
            Arguments.of(
                Language.ENGLISH, "Fraud grew.footnote:[https://example.org/case[\"Growth; Fraud\"^], example.org.]"
            ),
            Arguments.of(
                Language.POLISH,
                "Oszustw przybyło.footnote:[https://example.org/case[\"Wzrost; oszustwa\"^], example.org.]"
            )
        );
    }

    /*
     * A plain cited title before or after a linked one in the same note, so the link covers
     * neither of them.
     */
    static Stream<Arguments> titlesBesideALinkedTitle() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH,
                "Fraud grew.footnote:[_Annual ~ Review_, https://example.org/case[_Growth ~ Fraud_^], 2024.]"
            ),
            Arguments.of(
                Language.POLISH,
                "Oszustw przybyło.footnote:[_Przegląd ~ roczny_, https://example.org/case[_Wzrost ~ oszustwa_^], 2024.]"
            ),
            Arguments.of(
                Language.ENGLISH,
                "Fraud grew.footnote:[https://example.org/case[_Growth ~ Fraud_^], _Annual ~ Review_, 2024.]"
            ),
            Arguments.of(
                Language.POLISH,
                "Oszustw przybyło.footnote:[https://example.org/case[_Wzrost ~ oszustwa_^], _Przegląd ~ roczny_, 2024.]"
            )
        );
    }

    static Stream<Arguments> checkedWording() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH, "Fraud grew.footnote:[_Growth ~ Fraud_, 2024 ~ the latest edition.]", "2024 ~"
            ),
            Arguments.of(
                Language.POLISH, "Oszustw przybyło.footnote:[_Wzrost ~ oszustwa_, 2024 ~ najnowsze wydanie.]", "2024 ~"
            ),
            Arguments.of(
                Language.ENGLISH, "Fraud grew.footnote:[The report calls it _growth ~ fraud_ in its summary.]", "h ~"
            ),
            Arguments.of(
                Language.POLISH, "Oszustw przybyło.footnote:[Raport nazywa to _wzrost ~ oszustwa_ w podsumowaniu.]",
                "t ~"
            ),
            Arguments.of(Language.ENGLISH, "Fraud grew.footnote:[The author says \"growth ~ fraud\" here.]", "h ~"),
            Arguments.of(
                Language.POLISH, "Oszustw przybyło.footnote:[Autor pisze \"wzrost ~ oszustwa\" w tym miejscu.]", "t ~"
            ),
            Arguments.of(Language.ENGLISH, "Read link:https://example.org/case[_Growth ~ Fraud_^] first.", "h ~"),
            Arguments.of(
                Language.POLISH, "Przeczytaj link:https://example.org/case[_Wzrost ~ oszustwa_^] najpierw.", "t ~"
            ),
            Arguments.of(Language.ENGLISH, "Fraud grew.footnote:[_Growth ~ Fraud_ explains the case.]", "h ~"),
            Arguments.of(Language.POLISH, "Oszustw przybyło.footnote:[_Wzrost ~ oszustwa_ wyjaśnia przypadek.]", "t ~"),
            Arguments.of(Language.ENGLISH, "Fraud grew.footnote:[Compare _Growth ~ Fraud_, 2020.]", "h ~"),
            Arguments.of(Language.POLISH, "Oszustw przybyło.footnote:[Porównaj _Wzrost ~ oszustwa_, 2020.]", "t ~"),
            Arguments.of(
                Language.ENGLISH, "Prices rose.footnote:[A. Author: _Prices_. Boston: Press, 2009, pp. 22~32.]", "22~"
            ),
            Arguments.of(
                Language.POLISH, "Ceny wzrosły.footnote:[A. Autor: _Ceny_. Warszawa: Wydawnictwo, 2009, s. 22~32.]",
                "22~"
            )
        );
    }

    static Stream<Arguments> semicolonAfterTitle() {
        return Stream.of(
            Arguments.of(
                Language.ENGLISH, "Prices rose.footnote:[A. Author: _Prices; a guide_; see also the summary.]"
            ),
            Arguments.of(
                Language.POLISH, "Ceny wzrosły.footnote:[A. Autor: _Ceny; przewodnik_; zob. też podsumowanie.]"
            )
        );
    }

    @ParameterizedTest
    @MethodSource({"skippedTitles", "titlesBesideALinkedTitle"})
    void skipsTheExactTitleOfAWorkCitedInAnOrdinaryNote(Language language, String body, @TempDir Path root) {
        ParsedDocument document = document(root, language, body.replace(PLACEHOLDER, DASH.charAt(0)));
        assertEquals(List.of(), check(markup(), "NoDashes").findings(document));
        assertEquals(List.of(), check(prose(), "Semicolons").findings(document));
    }

    @ParameterizedTest
    @MethodSource("checkedWording")
    void checksTheAuthorsWordingAroundAndOutsideCitedTitles(
        Language language, String body, String before, @TempDir Path root
    ) {
        String written = body.replace(PLACEHOLDER, DASH.charAt(0));
        List<Finding> found = check(markup(), "NoDashes").findings(document(root, language, written));
        assertEquals(1, found.size());
        int expected = body.indexOf(before) + before.length();
        assertEquals(expected, found.getFirst().span().startColumn());
    }

    @ParameterizedTest
    @MethodSource("semicolonAfterTitle")
    void reportsASemicolonTheAuthorWritesRightAfterTheTitle(Language language, String body, @TempDir Path root) {
        List<Finding> found = check(prose(), "Semicolons").findings(document(root, language, body));
        assertEquals(1, found.size());
        assertEquals(body.lastIndexOf(';') + 1, found.getFirst().span().startColumn());
    }

    private static List<BuiltInCheck> markup() {
        return new MarkupChecks(NOTHING).all();
    }

    private static List<BuiltInCheck> prose() {
        return new ProseChecks(NOTHING).all();
    }

    private static BuiltInCheck check(List<BuiltInCheck> checks, String name) {
        return checks.stream().filter(rule -> name.equals(rule.id().name())).findFirst().orElseThrow();
    }

    @SneakyThrows
    private static ParsedDocument document(Path root, Language language, String body) {
        Path input = root.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + body + "\n");
        ProjectRepository repository = new ProjectRepository(root);
        return new DocumentParse(repository, repository.required(input), language).parsed();
    }
}
