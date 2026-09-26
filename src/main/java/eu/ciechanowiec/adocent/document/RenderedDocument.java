package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.asciidoctor.Options;
import org.asciidoctor.SafeMode;

/**
 * The document as a reader finally reads it, with the markup gone.
 *
 * <p>Almost every rule reads the sources, because the sources are what an author edits. One question
 * cannot be asked of them: whether Asciidoctor expanded a piece of markup at all. Markup that failed
 * to expand is still perfectly well-formed markup in the sources, and only the rendering shows it
 * standing in the prose as the characters the author typed.
 *
 * <p>What a reader reads excludes the parts a renderer sets aside to be shown literally, so the code,
 * the preformatted content, the scripts and the styles are dropped before the tags are stripped.
 * Markup shown as an example inside one of those is an example, not markup that failed.
 *
 * <p>Rendering is a pass of the whole document through the renderer, which costs more than any rule
 * that reads the outcome, and two rules read it. The sources are a value, so the rendering of a
 * document is kept for the lifetime of the process under the sources it was made from, and a rule
 * that asks second reads what the first rule read. That is also what lets the rules read it side by
 * side: the renderer is entered once for a document however many threads ask.
 *
 * @param source the expanded sources to render
 */
public record RenderedDocument(DocumentSource source) {

    private static final Pattern SET_ASIDE = Pattern.compile(
        "(?is)<(script|style|pre|code)\\b[^>]*>.*?</\\1\\s*>"
    );

    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private static final List<Pattern> DROPPED = List.of(SET_ASIDE, TAG);

    private static final String SPACE = " ";

    private static final Map<DocumentSource, String> SHOWN = new ConcurrentHashMap<>();

    /**
     * Renders the document and gives the text a reader reads in it.
     *
     * @return the rendered text, with the markup and the set-aside content dropped
     */
    public String visible() {
        return SHOWN.computeIfAbsent(this.source(), RenderedDocument::shownIn);
    }

    private static String shownIn(DocumentSource source) {
        String shown = new AsciidoctorEngine().converted(source.text(), options());
        for (Pattern dropped : DROPPED) {
            shown = dropped.matcher(shown).replaceAll(SPACE);
        }
        return shown;
    }

    private static Options options() {
        return Options.builder().safe(SafeMode.SAFE).standalone(false).build();
    }
}
