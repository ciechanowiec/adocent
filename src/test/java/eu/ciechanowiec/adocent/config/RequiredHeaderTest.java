package eu.ciechanowiec.adocent.config;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.YamlText;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The minimum every configured document header fragment keeps.
 *
 * <p>Each fragment is the built-in default with one line changed, so a refusal is owed to that line
 * alone.
 */
class RequiredHeaderTest {

    private static final String DEFAULT = new BuiltInDefaults().fragment("header").orElseThrow();

    private static final String PREFIX = "The document.header required document fragment ";

    @Test
    void acceptsTheBuiltInDefaultFragment() {
        assertDoesNotThrow(() -> new RequiredHeader().validated(DEFAULT));
    }

    @Test
    void namesTheLanguageAttributeOfTheCarriedCatalog() {
        assertEquals("lang", new RequiredHeader().languageAttribute());
    }

    @ParameterizedTest
    @ValueSource(strings = {":doctype: book", ":doctype: article"})
    void acceptsEitherDocumentType(String doctype) {
        assertDoesNotThrow(() -> new RequiredHeader().validated(replaced(":doctype: article", doctype)));
    }

    @ParameterizedTest
    @ValueSource(strings = {":example-caption!:", ":!example-caption:"})
    void acceptsEitherSpellingOfAnUnsetAttribute(String unset) {
        assertDoesNotThrow(() -> new RequiredHeader().validated(replaced(":!example-caption:", unset)));
    }

    @Test
    void acceptsAnyAuthorAndFurtherAttributesOfTheProject() {
        String fragment = replaced(":author: Herman Ciechanowiec", ":author: Anna Nowak") + "\n:experimental:";
        assertDoesNotThrow(() -> new RequiredHeader().validated(fragment));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ":doctype: article|:doctype: manual|`:doctype: article` or `:doctype: book` in place of `:doctype: manual`",
            ":toc: left|:toc: right|`:toc: left` in place of `:toc: right`",
            ":sectnumlevels: 5|:sectnumlevels: 4|`:sectnumlevels: 5` in place of `:sectnumlevels: 4`",
            ":sectnums:|:sectnums!:|`:sectnums:` in place of `:sectnums!:`",
            ":idprefix:|:idprefix: id-|`:idprefix:` in place of `:idprefix: id-`",
            ":source-highlighter: rouge|:source-highlighter: coderay|"
                + "`:source-highlighter: rouge` in place of `:source-highlighter: coderay`",
            ":!example-caption:|:example-caption: Example|"
                + "`:!example-caption:` in place of `:example-caption: Example`",
            ":author: Herman Ciechanowiec|:author!:|`:author:` with a nonblank value in place of `:author!:`"
        }
    )
    void refusesARequiredAttributeWithAnotherValue(String line, String written, String expected) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader().validated(replaced(line, written))
        );
        assertEquals(PREFIX + "has to declare " + expected, failure.getMessage());
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ":reproducible:|`:reproducible:`",
            ":email: herman@ciechanowiec.eu|`:email:` with a nonblank value",
            ":!example-caption:|`:!example-caption:`",
            ":idseparator: -|`:idseparator: -`"
        }
    )
    void refusesAFragmentWithoutARequiredAttribute(String line, String expected) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader().validated(replaced(line, "// " + line))
        );
        assertEquals(PREFIX + "has to declare " + expected, failure.getMessage());
    }

    @Test
    void refusesARequiredAttributeDeclaredTwice() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader().validated(DEFAULT + "\n:toc: left")
        );
        assertEquals(PREFIX + "declares the toc attribute more than once", failure.getMessage());
    }

    @Test
    void refusesALanguageDeclarationInTheSharedFragment() {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader().validated(DEFAULT + "\n:lang: en")
        );
        assertEquals(
            PREFIX + "can't declare `:lang: en`, because each document declares its own language on the line "
                + "after the fragment",
            failure.getMessage()
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "[]",
            "[{\"attribute\": \"lang\", \"requirement\": \"documentLanguage\"},"
                + " {\"attribute\": \"locale\", \"requirement\": \"documentLanguage\"}]"
        }
    )
    void refusesACatalogWithoutExactlyOneLanguageAttribute(String catalog) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader(new YamlText(catalog).parsed())
        );
        assertEquals("The document header catalog has to name exactly one language attribute", failure.getMessage());
    }

    @Test
    void refusesACatalogNamingAnUnknownRequirement() {
        String catalog = "[{\"attribute\": \"lang\", \"requirement\": \"documentLanguage\"},"
            + " {\"attribute\": \"toc\", \"requirement\": \"optional\"}]";
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> new RequiredHeader(new YamlText(catalog).parsed())
        );
        assertEquals("The document header catalog names the unknown requirement optional", failure.getMessage());
    }

    private static String replaced(String line, String replacement) {
        return DEFAULT.lines()
            .map(written -> written.equals(line) ? replacement : written)
            .collect(Collectors.joining("\n"));
    }
}
