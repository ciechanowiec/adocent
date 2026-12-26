package eu.ciechanowiec.adocent.document.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.engine.AsciidoctorEngine;
import eu.ciechanowiec.adocent.facts.parse.LanguageSupport;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.SneakyThrows;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;
import org.asciidoctor.ast.StructuralNode;
import org.asciidoctor.jruby.AsciidoctorJRuby;
import org.asciidoctor.log.LogRecord;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The selected native adapter produces typed membership evidence without trusting authored slots.
 */
class NativeCodeLanguageTest {

    private static final String CODERAY = "coderay";

    private static final String SLOT = "adocent-language-support";

    private static final String HEADER = "= Title\n:source-highlighter: coderay\n\n";

    private static final String PYTHON = "python";

    private static final String UNKNOWN = "notalanguage";

    private static final String LOOKUP_FAILURE = "the native scanner lookup failed";

    /*
     * Makes the lookup in the selected adapter's own scanner registry fail with an error that the
     * extension does not take for an unknown language, so only the native answer can produce a fact.
     */
    private static final String FAILING_LOOKUP = """
        require 'coderay'
        CodeRay::Scanners.singleton_class.prepend(Module.new do
          def [](*)
            raise '%s'
          end
        end)
        """.formatted(LOOKUP_FAILURE);

    @ParameterizedTest
    @CsvSource(
        {
            "python,true", "Python,true", "java,true", "JAVA,true", "js,true", "JS,false", "c++,true", "C++,false",
            "text,true", "Text,true", "plain,true", "plaintext,true", "Plain,false", "py,false", "notalanguage,false"
        }
    )
    void retainsTheSelectedAdaptersActualSymbolLookupAndConditionalCaseBehavior(String tag, boolean supported) {
        LanguageSupport fact = facts(new AsciidoctorEngine(), HEADER + code(tag)).getFirst().orElseThrow();
        assertEquals(new LanguageSupport(tag, CODERAY, supported), fact);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "= Title\n\n", "= Title\n:source-highlighter: rouge\n\n",
            "= Title\n:source-highlighter: coderay\n:coderay-unavailable:\n\n",
            "= Title\n\nThe gate is open.\n\n:source-highlighter: coderay\n\n"
        }
    )
    void declinesAbsentOtherUnavailableAndBodyOnlyEngineSelection(String header) {
        assertEquals(List.of(Optional.empty()), facts(new AsciidoctorEngine(), header + code(UNKNOWN)));
    }

    @Test
    void keepsHeaderSelectionWhenLaterAttributeTextNamesAnotherEngine() {
        assertEquals(
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false)),
            facts(
                new AsciidoctorEngine(), HEADER + "The gate is open.\n\n:source-highlighter: rouge\n\n" + code(UNKNOWN)
            ).getFirst()
        );
    }

    @Test
    void keepsUnknownFallbackUnsupportedAcrossColdWarmAndRepeatedNativeOccurrences() {
        AsciidoctorEngine engine = AsciidoctorEngine.isolated();
        String text = HEADER + code(UNKNOWN) + "\n\n" + code(PYTHON) + "\n\n" + code(UNKNOWN);
        List<Optional<LanguageSupport>> expected = List.of(
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false)),
            Optional.of(new LanguageSupport(PYTHON, CODERAY, true)),
            Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false))
        );
        assertEquals(expected, facts(engine, text));
        String rendered = engine.converted(text, options());
        assertEquals(expected, facts(engine, text));
        assertEquals(expected, facts(engine, text));
        assertEquals(rendered, engine.converted(text, options()));
    }

    @Test
    void retainsSelectedEngineFactsForSourceInsideANativeCell() {
        String text = HEADER + "[cols=\"a\"]\n|===\n|" + code(UNKNOWN) + "\n|===";
        assertEquals(
            List.of(Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false))), facts(new AsciidoctorEngine(), text)
        );
    }

    @Test
    void replacesAuthoredDocumentAndBlockScalarsWithFactsForTheActualNativeLanguage() {
        String header = HEADER.replace("\n\n", "\n:" + SLOT + ": supported\n\n");
        String supported = "[source,python,language=notalanguage," + SLOT + "=false]\n----\nprint(1)\n----";
        String unsupported = "[source,notalanguage," + SLOT + "=true]\n----\nprint(1)\n----";
        assertEquals(
            List.of(
                Optional.of(new LanguageSupport(PYTHON, CODERAY, true)),
                Optional.of(new LanguageSupport(UNKNOWN, CODERAY, false))
            ), facts(new AsciidoctorEngine(), header + supported + "\n\n" + unsupported)
        );
        assertEquals(
            List.of(Optional.empty()), facts(new AsciidoctorEngine(), "= Title\n:" + SLOT + ": true\n\n" + unsupported)
        );
    }

    @Test
    @SneakyThrows
    void refusesAParseWhenTheRealNativeLookupFails() {
        AsciidoctorEngine engine = AsciidoctorEngine.isolated();
        try (
            AsciidoctorJRuby runtime = engine.engine();
            ByteArrayInputStream script = new ByteArrayInputStream(FAILING_LOOKUP.getBytes(StandardCharsets.UTF_8))
        ) {
            assertEquals(
                List.of(Optional.of(new LanguageSupport(PYTHON, CODERAY, true))), facts(engine, HEADER + code(PYTHON))
            );
            runtime.rubyExtensionRegistry().loadClass(script);
            RuntimeException refusal = assertThrows(
                RuntimeException.class, () -> facts(engine, HEADER + code(PYTHON))
            );
            String message = String.valueOf(refusal.getMessage());
            assertTrue(message.endsWith(LOOKUP_FAILURE), message);
        }
    }

    private static List<Optional<LanguageSupport>> facts(AsciidoctorEngine engine, String text) {
        List<LogRecord> raised = new ArrayList<>();
        StructuralNode document = engine.loaded(text, options(), raised);
        assertTrue(raised.isEmpty(), raised.toString());
        return new NodeTree(document).withCells().stream().filter(node -> "listing".equals(node.getContext())).map(
            node -> Optional.ofNullable(node.getAttribute(SLOT))
                .map(value -> assertInstanceOf(LanguageSupport.class, value))
        ).toList();
    }

    private static String code(String language) {
        return "[source," + language + "]\n----\nprint(1)\n----";
    }

    private static Options options() {
        return Options.builder().safe(SafeMode.SAFE).standalone(false).sourcemap(true).toFile(false).build();
    }
}
