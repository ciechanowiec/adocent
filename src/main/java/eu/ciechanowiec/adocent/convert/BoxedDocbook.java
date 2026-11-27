package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DocBook with explicit boundaries around the blocks a DOCX draws in boxes, retaining example titles
 * outside them.
 *
 * <p>Asciidoctor writes a fixed shape for example, admonition and sidebar elements. Reading only those
 * delimiters preserves everything else byte for byte, including named entities Pandoc accepts without
 * an XML DTD. Comment and CDATA tokens are consumed whole so displayed markup cannot introduce a
 * boundary. Each open element is stacked, including unmarked examples, to retain nesting without
 * inspecting captions.
 *
 * <p>An example is marked inside its element, after its title, so that the title stays above the
 * box. An admonition and a sidebar are marked around their elements, so that a title stands in the
 * box. The label of an admonition is written as a paragraph of its own between the opening marker
 * and the element, so that the label opens the box. The label is read from the role the admonition
 * carries it in, which every admonition rendered for this route carries, and the role is taken off
 * again.
 *
 * @param text       the intermediate document Pandoc reads
 * @param boundaries the marked blocks, in document order
 */
record BoxedDocbook(String text, List<BoxBoundary> boundaries) {

    private static final String ADMONITIONS = "note|tip|important|warning|caution";

    private static final String SIDEBAR = "sidebar";

    private static final Pattern TOKENS = Pattern.compile(
        "(?U)<!--.*?-->|<!\\[CDATA\\[.*?]]>|<(?:informalexample|example)\\b[^>]*>"
            + "(?:\\s*<title>.*?</title>)?|<(?:sidebar|" + ADMONITIONS + ")\\b[^>]*>"
            + "|</(?:informalexample|example|sidebar|" + ADMONITIONS + ")>", Pattern.DOTALL
    );

    private static final Pattern NAME = Pattern.compile("</?(\\w+)");

    private static final Pattern ROLE = Pattern.compile("\\srole=\"([^\"]*)\"");

    private static final Pattern ENTITY = Pattern.compile("(?U)&(?!#?\\w+;)");

    private static final String PREFIX = "adocentbox";

    private static final String DECLARATION = "<!";

    BoxedDocbook {
        boundaries = List.copyOf(boundaries);
    }

    /**
     * Marks recognized examples, every admonition and every sidebar while preserving every original
     * byte between their delimiters.
     *
     * @param text the Asciidoctor-rendered DocBook
     * @return the prepared intermediate and its private boundaries
     */
    static BoxedDocbook in(String text) {
        BoxMarking marking = new BoxMarking(prefix(text), new ArrayList<>(), new ArrayDeque<>());
        StringBuilder written = new StringBuilder(text.length());
        Matcher tokens = TOKENS.matcher(text);
        while (tokens.find()) {
            String matched = tokens.group();
            String replacement = matched.startsWith("</") ? closed(matched, marking.open())
                : opened(matched, marking);
            tokens.appendReplacement(written, Matcher.quoteReplacement(replacement));
        }
        tokens.appendTail(written);
        if (!marking.open().isEmpty()) {
            throw new FailedRunException("The DocBook contains an unclosed " + marking.open().peek().element());
        }
        return new BoxedDocbook(written.toString(), marking.boundaries());
    }

    private static String prefix(String text) {
        StringBuilder prefix = new StringBuilder(PREFIX);
        while (text.contains(prefix)) {
            prefix.append('x');
        }
        return prefix.toString();
    }

    private static String opened(String token, BoxMarking marking) {
        return token.startsWith(DECLARATION) ? token : boxed(token, marking);
    }

    private static String boxed(String token, BoxMarking marking) {
        String element = name(token);
        if (SIDEBAR.equals(element)) {
            return sidebar(token, marking);
        }
        return BoxLook.admonition(element, false).isPresent() ? admonition(token, element, marking)
            : example(token, element, marking);
    }

    private static String sidebar(String token, BoxMarking marking) {
        BoxBoundary boundary = new BoxBoundary(marking.next(), BoxLook.sidebar(), false);
        marking.opened(new Opened(SIDEBAR, Optional.of(boundary), true));
        return marker(boundary.opening()) + token;
    }

    private static String example(String token, String element, BoxMarking marking) {
        Matcher role = ROLE.matcher(token.substring(0, token.indexOf('>')));
        Optional<BoxBoundary> boundary = role.find() ? ExampleRole.in(role.group(1)).map(
            value -> new BoxBoundary(marking.next(), value.look(), token.contains("<title>"))
        ) : Optional.empty();
        marking.opened(new Opened(element, boundary, false));
        return token + boundary.map(value -> marker(value.opening())).orElse("");
    }

    private static String admonition(String token, String element, BoxMarking marking) {
        Matcher role = ROLE.matcher(token);
        Optional<String> carried = role.find() ? AdmonitionLabels.label(role.group(1)) : Optional.empty();
        String label = carried.orElseThrow(
            () -> new FailedRunException("The DocBook holds an admonition the conversion did not label")
        );
        BoxLook look = BoxLook.admonition(element, !label.isBlank()).orElseThrow();
        BoxBoundary boundary = new BoxBoundary(marking.next(), look, false);
        marking.opened(new Opened(element, Optional.of(boundary), true));
        String paragraph = look.labelled() ? "<simpara><emphasis role=\"strong\">" + escaped(label)
            + "</emphasis></simpara>" : "";
        return marker(boundary.opening()) + paragraph + unlabelled(token, role);
    }

    /*
     * The opening tag with the roles the author gave and without the carried label, and without the
     * attribute at all where the label was the only role.
     */
    private static String unlabelled(String token, MatchResult role) {
        String roles = AdmonitionLabels.without(role.group(1));
        return token.substring(0, role.start()) + (roles.isEmpty() ? "" : " role=\"" + roles + "\"")
            + token.substring(role.end());
    }

    private static String closed(String token, Deque<Opened> open) {
        String element = name(token);
        if (open.isEmpty() || !open.peek().element().equals(element)) {
            throw new FailedRunException("The DocBook contains a closing " + element + " without its opening");
        }
        Opened opened = open.pop();
        String marked = opened.boundary().map(value -> marker(value.closing())).orElse("");
        return opened.around() ? token + marked : marked + token;
    }

    private static String name(String token) {
        Matcher name = NAME.matcher(token);
        return name.lookingAt() ? name.group(1) : "";
    }

    /*
     * A label is text the renderer has already converted, as a title is, so a character reference it
     * holds is kept and only what would end the markup early is escaped.
     */
    private static String escaped(String label) {
        return ENTITY.matcher(label).replaceAll("&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String marker(String identity) {
        return "<simpara><anchor xml:id=\"" + identity + "\"/></simpara>";
    }

    /*
     * One element still open, with its boundary where it is boxed, and whether its markers stand
     * around the element rather than inside it.
     */
    private record Opened(String element, Optional<BoxBoundary> boundary, boolean around) {
    }

    /*
     * The marking of one document: the stem every bookmark is named from, the boundaries found so
     * far, and the elements still open.
     */
    private record BoxMarking(String prefix, List<BoxBoundary> boundaries, Deque<Opened> open) {

        String next() {
            return this.prefix() + this.boundaries().size();
        }

        void opened(Opened element) {
            this.open().push(element);
            element.boundary().ifPresent(this.boundaries()::add);
        }
    }
}
