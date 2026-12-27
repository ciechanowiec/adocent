package eu.ciechanowiec.adocent.rule.markup.mark;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.IsolatedAccount;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.SneakyThrows;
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
            "The `deposit`s and the `keys` here.|`"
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
