package eu.ciechanowiec.adocent.rule.convention;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.EnglishText;
import eu.ciechanowiec.adocent.rule.PolishText;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CompanyAcronymPeriodsTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', textBlock = """
            ENGLISH|ABC S.K.A. and DEF P.S.A. operate.|0
            POLISH|ABC S.K.A. i DEF P.S.A. działają.|0
            ENGLISH|S.K.A. and P.S.A. are statutory forms.|0
            POLISH|S.K.A. i P.S.A. są formami ustawowymi.|0
            ENGLISH|ABC S.A. and DEF sp. z o.o. operate.|0
            POLISH|ABC S.A. i DEF sp. z o.o. działają.|0
            ENGLISH|A.B.C. and D.N.A. are abbreviations.|2
            POLISH|A.B.C. i D.N.A. są skrótami.|2
            ENGLISH|U.S.K.A. and P.S.A.B. are labels.|2
            POLISH|U.S.K.A. i P.S.A.B. są etykietami.|2
            ENGLISH|S.K.A.extra and P.S.A.2 are labels.|2
            POLISH|S.K.A.extra i P.S.A.2 są etykietami.|2
            ENGLISH|S.K.A._suffix and P.S.A.ż are labels.|2
            POLISH|S.K.A._suffix i P.S.A.ż są etykietami.|2
            ENGLISH|The forms are S.K.A., P.S.A.|0
            POLISH|To formy S.K.A., P.S.A.|0
            ENGLISH|ABC S.K.A. and A.B.C. operate.|1
            POLISH|ABC S.K.A. i A.B.C. działają.|1
            ENGLISH|The spelling `A.B.C.` remains literal.|0
            POLISH|Zapis `A.B.C.` pozostaje dosłowny.|0
            """
    )
    void keepsCanonicalCompanyFormsAndReportsOtherDottedAcronyms(
        Language language, String body, int expected, @TempDir Path root
    ) {
        assertEquals(
            expected, language == Language.ENGLISH ? new EnglishText(root).checked(new AcronymPeriods(), body).size()
                : new PolishText(root).checked(new AcronymPeriods(), body).size(), body
        );
    }
}
