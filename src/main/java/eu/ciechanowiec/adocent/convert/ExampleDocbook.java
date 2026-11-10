package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DocBook with explicit example boundaries, retaining titles outside the future boxes.
 *
 * <p>Asciidoctor writes a fixed shape for example elements. Reading only those delimiters preserves
 * everything else byte for byte, including named entities Pandoc accepts without an XML DTD. Comment
 * and CDATA tokens are consumed whole so displayed markup cannot introduce a boundary. Each open
 * example is stacked, including unmarked examples, to retain nesting without inspecting captions.
 *
 * @param text       the intermediate document Pandoc reads
 * @param boundaries the marked examples, in document order
 */
record ExampleDocbook(String text, List<ExampleBoundary> boundaries) {

    private static final Pattern TOKENS = Pattern.compile(
        "(?U)<!--.*?-->|<!\\[CDATA\\[.*?]]>|<(?:informalexample|example)\\b[^>]*>"
            + "(?:\\s*<title>.*?</title>)?|</(?:informalexample|example)>", Pattern.DOTALL
    );

    private static final Pattern ROLE = Pattern.compile("\\srole=\"([^\"]*)\"");

    private static final String PREFIX = "adocentbox";

    private static final String DECLARATION = "<!";

    ExampleDocbook {
        boundaries = List.copyOf(boundaries);
    }

    /**
     * Marks recognized examples while preserving every original byte between their delimiters.
     *
     * @param text the Asciidoctor-rendered DocBook
     * @return the prepared intermediate and its private boundaries
     */
    static ExampleDocbook in(String text) {
        List<ExampleBoundary> boundaries = new ArrayList<>();
        Deque<Optional<ExampleBoundary>> open = new ArrayDeque<>();
        String prefix = prefix(text);
        StringBuilder written = new StringBuilder(text.length());
        Matcher tokens = TOKENS.matcher(text);
        while (tokens.find()) {
            String matched = tokens.group();
            String replacement = matched.startsWith("</") ? closed(matched, open)
                : opened(matched, open, boundaries, prefix);
            tokens.appendReplacement(written, Matcher.quoteReplacement(replacement));
        }
        tokens.appendTail(written);
        if (!open.isEmpty()) {
            throw new FailedRunException("The DocBook contains an unclosed example");
        }
        return new ExampleDocbook(written.toString(), boundaries);
    }

    private static String prefix(String text) {
        StringBuilder prefix = new StringBuilder(PREFIX);
        while (text.contains(prefix)) {
            prefix.append('x');
        }
        return prefix.toString();
    }

    private static String opened(
        String token, Deque<Optional<ExampleBoundary>> open, List<ExampleBoundary> boundaries, String prefix
    ) {
        if (token.startsWith(DECLARATION)) {
            return token;
        }
        Matcher role = ROLE.matcher(token.substring(0, token.indexOf('>')));
        Optional<ExampleBoundary> boundary = role.find() ? ExampleRole.in(role.group(1))
            .map(value -> new ExampleBoundary(prefix + boundaries.size(), value, token.contains("<title>")))
            : Optional.empty();
        open.push(boundary);
        boundary.ifPresent(boundaries::add);
        return token + boundary.map(value -> marker(value.opening())).orElse("");
    }

    private static String closed(String token, Deque<Optional<ExampleBoundary>> open) {
        if (open.isEmpty()) {
            throw new FailedRunException("The DocBook contains an example closing without an opening");
        }
        return open.pop().map(value -> marker(value.closing())).orElse("") + token;
    }

    private static String marker(String identity) {
        return "<simpara><anchor xml:id=\"" + identity + "\"/></simpara>";
    }
}
