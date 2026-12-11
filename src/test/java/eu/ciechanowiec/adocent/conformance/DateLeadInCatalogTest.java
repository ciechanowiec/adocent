package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.LegalProseWording;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.DateLeadInForm;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class DateLeadInCatalogTest {

    @Test
    void suppliesTheThreePrepositionsAndStableCorrectionWording() {
        assertEquals(
            List.of(
                new DateLeadInForm("z dnia", "z"), new DateLeadInForm("od dnia", "od"),
                new DateLeadInForm("do dnia", "do")
            ), PolishLegalNotation.dateLeadIns()
        );
        assertEquals(LegalProseWording.DATE_LEAD_IN, LegalProseWording.identified("legal.prose.dateLeadIn"));
        assertEquals(
            "Napisz '%s' zamiast '%s'.", WordingCatalog.carried()
                .text(LegalProseWording.DATE_LEAD_IN, Language.POLISH)
        );
        assertEquals(
            "Write '%s' instead of '%s'.", WordingCatalog.carried()
                .text(LegalProseWording.DATE_LEAD_IN, Language.ENGLISH)
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[]", "[{}]", "[\"z dnia\"]", "[{\"form\":\"z dnia\"}]",
            "[{\"form\":\"\",\"canonical\":\"z\"}]", "[{\"form\":\"z dnia\",\"canonical\":\"\"}]",
            "[{\"form\":\" z dnia\",\"canonical\":\"z\"}]",
            "[{\"form\":\"z dnia\",\"canonical\":\"z \"}]",
            "[{\"form\":\"z dnia\",\"canonical\":\"z\",\"unknown\":true}]",
            "[{\"form\":\"z dnia\",\"canonical\":\"z\"},{\"form\":\"z dnia\",\"canonical\":\"z\"}]"}
    )
    void rejectsMissingPaddedDuplicatedAndUnknownCatalogData(String entries) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        catalog.set("dateLeadIns", JsonMapper.shared().readTree(entries));
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }

    @Test
    void requiresTheDateLeadInCatalog() {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        catalog.remove("dateLeadIns");
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }
}
