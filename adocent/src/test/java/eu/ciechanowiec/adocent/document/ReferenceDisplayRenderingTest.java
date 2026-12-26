package eu.ciechanowiec.adocent.document;

import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReferenceDisplayRenderingTest {

    @ParameterizedTest
    @MethodSource("labels")
    void retainsTheNativeDisplayAndRoleBoundary(String body, String rendered, @TempDir Path root) {
        DocumentSource source = new Fixtures(root).sources(
            "= Title\n\nSee xref:#target[" + body
                + "].\n\n[[target]]\n== Payment Dates, Fees\n"
        );
        String html = new AsciidoctorEngine().converted(
            source.text(),
            Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains(rendered), html);
    }

    @Test
    void retainsEqualsAndCommasInNativeAngleLabels(@TempDir Path root) {
        DocumentSource source = new Fixtures(root).sources(
            """
                = Title

                See <<target,role=jump>> and \
                <<target,above,role=jump>>.

                [[target]]
                == Target
                """
        );
        String html = new AsciidoctorEngine().converted(
            source.text(), Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains("<a href=\"#target\">role=jump</a>"), html);
        assertTrue(html.contains("<a href=\"#target\">above,role=jump</a>"), html);
    }

    @ParameterizedTest
    @MethodSource({"blockCodeContexts", "literalCodeContexts", "escapedCodeContexts"})
    void distinguishesNativeCodeFromLiteralBackticks(String written, String rendered) {
        String html = new AsciidoctorEngine().converted(
            written, Options.builder().safe(SafeMode.SAFE).standalone(false).build()
        );
        assertTrue(html.contains(rendered), html);
    }

    private static Stream<Arguments> blockCodeContexts() {
        return Stream.of(
            Arguments.of(
                "= Title\n\nOpening `word.\n\nSee xref:#missing[the target].\n\nClosing word` text.\n",
                "<p>See <a href=\"#missing\">the target</a>.</p>"
            ),
            Arguments.of(
                "= Title\n\n* Opening `word.\n* See xref:#missing[the target].\n* Closing word` text.\n",
                "<p>See <a href=\"#missing\">the target</a>.</p>"
            ),
            Arguments.of(
                """
                    = Title

                    [cols="1,1,1"]
                    |===
                    |Opening `word. |See xref:#missing[the \
                    target]. |Closing word` text.
                    |===
                    """,
                "<p class=\"tableblock\">See <a href=\"#missing\">the target</a>.</p>"
            ),
            Arguments.of(
                "= Title\n\na`b xref:#missing[the target] c`d\n",
                "<p>a`b <a href=\"#missing\">the target</a> c`d</p>"
            ),
            Arguments.of(
                "= Title\n\nSee `xref:#missing[the target]` now.\n",
                "<p>See <code><a href=\"#missing\">the target</a></code> now.</p>"
            )
        );
    }

    private static Stream<Arguments> literalCodeContexts() {
        return Stream.of(
            Arguments.of(
                "= Title\n\nSee ``xref:#missing[the target]`` now.\n",
                "<p>See <code><a href=\"#missing\">the target</a></code> now.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee `the\nxref:#missing[the target]` now.\n",
                "<p>See <code>the\n<a href=\"#missing\">the target</a></code> now.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee \\`xref:#missing[the target]` now.\n",
                "<p>See `<a href=\"#missing\">the target</a>` now.</p>"
            ),
            Arguments.of(
                """
                    = Title

                    * Opening `word.
                    * See `xref:#missing[the target]` now.
                    * Closing \
                    word` text.
                    """,
                "<p>See <code><a href=\"#missing\">the target</a></code> now.</p>"
            ),
            Arguments.of(
                """
                    = Title

                    Opening `word.

                    ----
                    example
                    ----

                    See xref:#missing[the \
                    target].

                    Closing word` text.
                    """,
                "<p>See <a href=\"#missing\">the target</a>.</p>"
            )
        );
    }

    private static Stream<Arguments> escapedCodeContexts() {
        return Stream.of(
            Arguments.of(
                "= Title\n\nSee \\``literal`` xref:#missing[the target] ``other``.\n",
                "<p>See <code>`literal`</code> <a href=\"#missing\">the target</a> <code>other</code>.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee \\`literal.`; xref:#missing[the target] `other`.\n",
                "<p>See `literal.`; <a href=\"#missing\">the target</a> <code>other</code>.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee \\``xref:#missing[the target]`` now.\n",
                "<p>See <code>`<a href=\"#missing\">the target</a>`</code> now.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee a\\``xref:#missing[the target]`` now.\n",
                "<p>See a``<a href=\"#missing\">the target</a>`` now.</p>"
            ),
            Arguments.of(
                "= Title\n\nSee \\\\``xref:#missing[the target]`` now.\n",
                "<p>See ``<a href=\"#missing\">the target</a>`` now.</p>"
            )
        );
    }

    private static Stream<Arguments> labels() {
        return Stream.of(
            Arguments.of("\"Payment Dates, Fees\"", "<a href=\"#target\">\"Payment Dates, Fees\"</a>"),
            Arguments.of(
                "\"Payment Dates, Fees\",role=jump", "<a href=\"#target\" class=\"jump\">Payment Dates, Fees</a>"
            ),
            Arguments.of("Payment Dates, Fees,role=jump", "<a href=\"#target\" class=\"jump\">Payment Dates</a>"),
            Arguments.of("role=jump", "<a href=\"#target\" class=\"jump\">Payment Dates, Fees</a>"),
            Arguments.of("\"\",role=jump", "<a href=\"#target\" class=\"jump\"></a>"),
            Arguments.of(
                "\"The \\\"quoted\\\" term\",role=jump", "<a href=\"#target\" class=\"jump\">The \"quoted\" term</a>"
            ),
            Arguments.of(
                "\"The closing \\] mark\",role=jump", "<a href=\"#target\" class=\"jump\">The closing ] mark</a>"
            ),
            Arguments.of(
                "Payment Dates,role=\"jump\\]tag\"", "<a href=\"#target\" class=\"jump]tag\">Payment Dates</a>"
            ),
            Arguments.of("a lint run^", "<a href=\"#target\">a lint run^</a>"),
            Arguments.of("&#32;", "<a href=\"#target\">&#32;</a>"),
            Arguments.of("&nbsp;", "<a href=\"#target\">&nbsp;</a>"),
            Arguments.of("&#160;", "<a href=\"#target\">&#160;</a>"),
            Arguments.of("&#65;", "<a href=\"#target\">&#65;</a>"),
            Arguments.of("", "<a href=\"#target\">Payment Dates, Fees</a>")
        );
    }
}
