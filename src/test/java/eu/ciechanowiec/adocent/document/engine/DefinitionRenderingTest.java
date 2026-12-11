package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.stream.Stream;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DefinitionRenderingTest {

    @ParameterizedTest
    @MethodSource("definitions")
    void retainsTheExplicitNameTargetAndAuthoredDisplay(String body, String declaration, String link) {
        String html = new AsciidoctorEngine().converted(
            "= Terms\n\n" + body,
            Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains(declaration), html);
        assertTrue(html.contains(link), html);
    }

    private static Stream<Arguments> definitions() {
        return Stream.of(
            Arguments.of(
                """
                    A [[deposit]]_rental deposit_ is a sum held as security.

                    The tenant pays \
                    xref:#deposit[rental deposit].""",
                "<a id=\"deposit\"></a><em>rental deposit</em> is a sum held as security.",
                "<a href=\"#deposit\">rental deposit</a>"
            ),
            Arguments.of(
                """
                    A project's [[budget]]_Approved Budget_ is the spending limit authorized by its \
                    board.

                    The team checks xref:#budget["approved budget",role=jump].""",
                "<a id=\"budget\"></a><em>Approved Budget</em> is the spending limit authorized by its board.",
                "<a href=\"#budget\" class=\"jump\">approved budget</a>"
            ),
            Arguments.of(
                """
                    [[limit-dnia]]_Limit Dnia_ to kwota przyjęta przez radę.

                    Zespół sprawdza \
                    xref:#limit-dnia[limit dnia].""",
                "<a id=\"limit-dnia\"></a><em>Limit Dnia</em> to kwota przyjęta przez radę.",
                "<a href=\"#limit-dnia\">limit dnia</a>"
            ),
            Arguments.of(
                """
                    W umowie [[kaucja]]_kaucja_ jest kwotą wpłacaną jako zabezpieczenie.

                    Najemca \
                    wpłaca xref:#kaucja[kaucja].""",
                "<a id=\"kaucja\"></a><em>kaucja</em> jest kwotą wpłacaną jako zabezpieczenie.",
                "<a href=\"#kaucja\">kaucja</a>"
            )
        );
    }
}
