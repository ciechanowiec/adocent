package eu.ciechanowiec.adocent.document.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Where a bare address ends once its special characters have become character references.
 *
 * <p>Each row holds a paragraph, the address its link has to lead to, and what has to follow the link.
 */
class BareAddressTest {

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
            "https://example.com/items/<id> x|https://example.com/items/&lt;id&gt;| x",
            "https://example.com/items/<id>. x|https://example.com/items/&lt;id&gt;|. x",
            "https://example.com/items/<id>; x|https://example.com/items/&lt;id&gt;|; x",
            "(https://example.com/items/<id>); x|https://example.com/items/&lt;id&gt;|); x",
            "https://example.com/<id>/lines x|https://example.com/&lt;id&gt;/lines| x",
            "https://example.com/<first>/<second> x|https://example.com/&lt;first&gt;/&lt;second&gt;| x",
            "https://example.com/?first=1& x|https://example.com/?first=1&amp;| x",
            "https://example.com/?first=1&second=2 x|https://example.com/?first=1&amp;second=2| x",
            "https://example.com/items... x|https://example.com/items|&#8230;&#8203; x",
            "https://example.com/items; x|https://example.com/items|; x",
            "https://example.com/items: x|https://example.com/items|: x",
            "https://example.com/items, x|https://example.com/items|, x",
            "<https://example.com/items> x|https://example.com/items| x"
        }
    )
    void endsAnAddressAfterAWholeCharacter(String written, String address, String after) {
        assertEquals(
            "<p><a href=\"%1$s\" class=\"bare\">%1$s</a>%2$s</p>".formatted(address, after), paragraph(written)
        );
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|', value = {
            "https://example.com/items/<id>[items] x|<a href=\"https://example.com/items/&lt;id&gt;\">items</a> x",
            "\\https://example.com/items x|https://example.com/items x"
        }
    )
    void leavesAnAddressWithBracketsAndAnEscapedOneAsTheyWere(String written, String rendered) {
        assertEquals("<p>%s</p>".formatted(rendered), paragraph(written));
    }

    private static String paragraph(String written) {
        String page = new AsciidoctorEngine().converted(
            written, Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        return page.substring(page.indexOf("<p>"), page.indexOf("</p>") + "</p>".length()).replaceFirst(
            "<p>\\(", "<p>"
        );
    }
}
