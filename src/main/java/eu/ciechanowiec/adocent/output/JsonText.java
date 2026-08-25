package eu.ciechanowiec.adocent.output;

import java.io.StringWriter;
import java.util.function.Consumer;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/*
 * One piece of command output, written into memory rather than onto the console.
 *
 * A command that ends without finishing writes zero JSON bytes, so nothing may reach standard output
 * until everything behind the output has succeeded. Writing into a string is what makes that true by
 * construction: the console is handed a finished answer, and a failure part of the way through
 * leaves nothing to take back.
 */
record JsonText(Consumer<JsonGenerator> written) {

    private static final String INDENT = "  ";

    private static final String LINE_BREAK = "\n";

    String value() {
        StringWriter into = new StringWriter();
        try (JsonGenerator generator = mapper().createGenerator(into)) {
            this.written().accept(generator);
        }
        return into.toString();
    }

    /*
     * The layout is the one the specification's own examples are written in: two spaces of indent
     * and no space before the colon.
     */
    private static ObjectMapper mapper() {
        DefaultPrettyPrinter.Indenter indenter = new DefaultIndenter(INDENT, LINE_BREAK);
        return JsonMapper.builder()
            .defaultPrettyPrinter(
                new DefaultPrettyPrinter()
                    .withSeparators(
                        Separators.createDefaultInstance()
                            .withObjectNameValueSpacing(Separators.Spacing.AFTER)
                    )
                    .withObjectIndenter(indenter)
                    .withArrayIndenter(indenter)
            )
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();
    }
}
