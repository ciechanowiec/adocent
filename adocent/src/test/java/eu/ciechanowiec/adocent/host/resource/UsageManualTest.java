package eu.ciechanowiec.adocent.host.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.host.Checkout;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.nio.file.Files;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UsageManualTest {

    private static final String PREFIX = "include::adocent/src/main/resources/reference/";

    @Test
    @SneakyThrows
    void packagesTheProductManualWithoutFilteringOrSubstitutingTheStarter() {
        assertEquals(
            Files.readString(Checkout.resolved("README.adoc")), new CarriedResource("/usage/README.adoc").text()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "= Tytuł\r\n\n{docname} $1 \\n", "\\include::sections/example.adoc[]\n"})
    void preservesSourceThatContainsNoReferenceInclude(String source) {
        assertEquals(source, UsageManual.expanded(source));
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", ""})
    void expandsAReferenceWithOrWithoutAFinalLineEnding(String ending) {
        String catalog = new CarriedResource("/reference/rule-wording.json").text();
        assertEquals(catalog, UsageManual.expanded(PREFIX + "rule-wording.json[]" + ending));
    }

    @Test
    void preservesIncludeOrderAndRepeatedListings() {
        String commands = new CarriedResource("/reference/commands.json").text();
        String schema = new CarriedResource("/reference/adocent.schema.json").text();
        String source = "= Manual\n\n" + PREFIX + "commands.json[]\n\n"
            + PREFIX + "adocent.schema.json[]\n" + PREFIX + "commands.json[]\nEnd\n";
        assertEquals("= Manual\n\n" + commands + "\n" + schema + commands + "End\n", UsageManual.expanded(source));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "include::https://example.com/manual.json[]", "include::/etc/passwd[]",
            "include::adocent/src/main/resources/reference/../commands.json[]",
            "include::adocent/src/main/resources/reference/commands.json[lines=1..2]",
            "include::adocent/src/main/resources/reference/commands.json[opts=optional]",
            "include::{reference}/commands.json[]", "include::sections/example.adoc[]", "include::"
        }
    )
    void rejectsUnsupportedIncludesInsteadOfLeavingThemInTheOutput(String directive) {
        FailedRunException failure = assertThrows(
            FailedRunException.class, () -> UsageManual.expanded("= Manual\n" + directive + "\n")
        );
        assertEquals("The usage manual carries an unsupported include: " + directive, failure.getMessage());
    }

    @Test
    void reportsAMissingReferenceAfterEarlierListingsHaveBeenRead() {
        String source = PREFIX + "commands.json[]\n" + PREFIX + "absent-reference.json[]\n";
        FailedRunException failure = assertThrows(FailedRunException.class, () -> UsageManual.expanded(source));
        assertEquals("The adocent JAR carries no resource /reference/absent-reference.json", failure.getMessage());
    }
}
