package eu.ciechanowiec.adocent.rule.markup.mark;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The expected answers are those of Asciidoctor, which renders the marks of each open span as characters.
 */
class OpenSpanTest {

    private static final int LONG = 10_000;

    private static final String LINK_TEXTS
        = ".. [[ro]]The city runs https://example.com/rental[_Rental Office (RO)_^], its office for tenants. "
            + "[[ho]]The state runs https://example.com/housing#overview[_the Housing Office (HO)_^], the office here.";

    private static final Pattern MARKUP = Pattern.compile("<[^>]*>|&#[0-9]+;");

    private static final Pattern MARK = Pattern.compile("[_*#`]");

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "The _deposit_s of all tenants.|_",
            "The *deposit*footnote:[A copy.] of a tenant.|*",
            "The #[to be signed]#footnote:[A copy.] here.|#",
            "The `deposit`s of all tenants.|`",
            "The [.lang-pl]_kaucja_mi here.|_",
            "The [.underline]#deposit#s here.|#",
            "The (_a b_c) and more.|_",
            "The _*x*_s here.|_",
            "The _x_ż here.|_",
            "The _deposit_s and the _keys_ here.|_",
            "The `deposit`s and the `keys` here.|`",
            "The (_deposit_), the (_key_s) and the (_lease_) here.|_",
            "The (`deposit`), the (`key`s) and the (`lease`) here.|`",
            "The `+a_b+`s and the `+a_b+` of all tenants.|`",
            "The `+a_b+`footnote:[A copy.] of a tenant.|`"
        }
    )
    void findsASpanTextIsGluedTo(String line, String mark, @TempDir Path workspace) {
        assertEquals(List.of(mark), marks(workspace, line));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The __deposit__s and the ``deposit``s of all tenants.",
            "The _deposit_, the (*deposit*) and the \"_deposit_\" here.",
            "The snake_case_name, 2*3*4 and a#b#c here.",
            "The \\_deposit_s here.",
            "The $$_deposit_s$$ and +_deposit_s+ here.",
            "The xref:#a_b[text] and link:https://example.org/#a_b#c[text] here.",
            "The x;_deposit_s and the `a_b_c` here.",
            "The say\"`deposit`s here.",
            "The _R_² of 5 *m*² and `x`½ here.",
            "The _user_id_, *a*b*, `a`b` and [.lang-pl]#a#b c# here."
        }
    )
    void passesOverEveryOtherMark(String line, @TempDir Path workspace) {
        assertEquals(List.of(), marks(workspace, line));
    }

    /*
     * Asciidoctor renders each of these spans, and shows no mark as a character.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            LINK_TEXTS,
            "The (_deposit_), the (_keys_) and the (_lease_) here.",
            "The (*deposit*), the (*keys*) and the (*lease*) here.",
            "The (#deposit#), the (#keys#) and the (#lease#) here.",
            "The (`deposit`), the (`keys`) and the (`lease`) here.",
            "The \"`(deposit)`\", the (`keys`) and the (`lease`) here.",
            "The (`+deposit+`), the `+keys+`/`lease` and the `+--all+`-`none` here.",
            "The [.lang-pl]_kaucja (x)_, the (_keys_) and the (_lease_) here.",
            "The _deposit\nof (all)_, the (_keys_) and the (_lease_) here.",
            ". The _deposit\nof (all)_, the (_keys_) here.\n. The (_lease_) here."
        }
    )
    void passesOverEverySpanAsciidoctorRenders(String text, @TempDir Path workspace) {
        String html = new AsciidoctorEngine().converted(
            text, Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertFalse(MARK.matcher(MARKUP.matcher(html).replaceAll("")).find(), html);
        assertEquals(List.of(), marks(workspace, text));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The file _tmp is here.",
            "The file (_tmp is here.",
            "The page https://example.org/_tmp is here.",
            "The literal `_tmp` is here.",
            ". The file (_tmp is here.\n. The file (_log is here.",
            "|===\n|The file (_tmp |The file (_log\n|===",
            "|===\n|The file (_tmp |The (_keys_) here\n|The literal (`tmp |The (`keys`) here\n|===",
            "[format=csv]\n|===\n_id,user_id\n|===",
            "[separator=!]\n|===\n!The file (_tmp !The (_keys_) here\n|===",
            "|===\na|\n!===\n!The file (_tmp !The (_keys_) here\n!===\n|==="
        }
    )
    void keepsALoneMarkWithinItsParagraphItemOrCell(String earlier, @TempDir Path workspace) {
        assertEquals(
            List.of(),
            marks(workspace, earlier + "\n\nThe (_deposit_) and the (_keys_) are here.\n\n" + LINK_TEXTS)
        );
    }

    /*
     * Asciidoctor renders each of these marks as the character the author meant.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "The file _config.yml holds the settings,\nand the field user_id names the tenant.",
            "The files *.java are here,\nand the size is 2*3 metres.",
            "The literal +_deposit\nof all_s+ stays here.",
            "The `+_deposit\nof all_s+` stays here.",
            "|===\n|The file _config.yml holds the settings,\nand the field user_id names the tenant.\n|==="
        }
    )
    void pairsNoLoneMarkWithOneOfALaterLine(String text, @TempDir Path workspace) {
        assertEquals(List.of(), marks(workspace, text));
    }

    @Test
    void readsAMarkAfterAnOpeningBracketAsAnOpeningOne(@TempDir Path workspace) {
        assertEquals(
            List.of(), marks(workspace, "The file _tmp and https://example.org/housing[_the Office_^] here.")
        );
    }

    @Test
    void findsASpanAfterALoneMarkOfAnEarlierLine(@TempDir Path workspace) {
        assertEquals(List.of("_"), marks(workspace, "The file _tmp is here,\nand the (_deposit_s of tenants."));
    }

    @Test
    void readsAVeryLongLine(@TempDir Path workspace) {
        String text = "word ".repeat(LONG);
        assertEquals(
            List.of("*"), marks(workspace, "The *deposit " + text + "end* here and the *key*s " + text + "here.")
        );
    }

    @SneakyThrows
    private static List<String> marks(Path workspace, String line) {
        IsolatedAccount.repositoryAt(workspace);
        Path document = Files.writeString(workspace.resolve("README.adoc"), "= Title\n\n" + line + "\n");
        ProjectRepository repository = new ProjectRepository(workspace);
        return OpenSpan.in(new DocumentParse(repository, repository.required(document), Language.ENGLISH).parsed())
            .stream()
            .map(OpenSpan::mark).toList();
    }
}
