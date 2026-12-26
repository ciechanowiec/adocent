package eu.ciechanowiec.adocent.conformance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CatalogSample;
import eu.ciechanowiec.adocent.notation.CompanyForm;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.node.ContainerNode;
import tools.jackson.databind.node.ObjectNode;

class CompanyFormCatalogTest {

    @Test
    void preservesAllStatutoryFormsAndTheirVerifiedProvisions() {
        assertEquals(
            List.of("sp. j.", "sp.p.", "sp.k.", "S.K.A.", "spółka z o.o.", "sp. z o.o.", "P.S.A.", "S.A."),
            PolishLegalNotation.companyAbbreviations()
        );
        assertEquals(
            List.of(
                "art. 24 § 2 k.s.h.", "art. 90 § 2 k.s.h.", "art. 104 § 2 k.s.h.", "art. 127 § 2 k.s.h.",
                "art. 160 § 2 k.s.h.", "art. 160 § 2 k.s.h.", "art. 300^8^ § 2 k.s.h.", "art. 305 § 2 k.s.h."
            ),
            PolishLegalNotation.companyForms().stream().map(CompanyForm::basis).toList()
        );
        assertTrue(
            PolishLegalNotation.companyForms().stream().noneMatch(form -> form.rejected().contains(form.abbreviation()))
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"abbreviation", "form", "basis", "rejected"})
    void refusesMissingCompanyContractFields(String field) {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        ((ObjectNode) catalog.get("companyForms").get(0)).remove(field);
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }

    @Test
    void refusesAnEmptyRejectionList() {
        ObjectNode catalog = (ObjectNode) new CatalogSample("polish-legal-notation").parsed();
        ((ContainerNode<?>) catalog.get("companyForms").get(0).get("rejected")).removeAll();
        assertThrows(
            FailedRunException.class, () -> new CatalogSample("polish-legal-notation").validate(catalog.toString())
        );
    }
}
