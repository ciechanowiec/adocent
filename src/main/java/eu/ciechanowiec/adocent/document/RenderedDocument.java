package eu.ciechanowiec.adocent.document;

import eu.ciechanowiec.adocent.api.DocumentSource;
import java.util.List;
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
 * @param source the expanded sources to render
 */
public record RenderedDocument(DocumentSource source) {

    private static final Pattern SET_ASIDE = Pattern.compile(
        "(?is)<(script|style|pre|code)\\b[^>]*>.*?</\\1\\s*>"
    );

    private static final Pattern TAG = Pattern.compile("<[^>]*>");

    private static final List<Pattern> DROPPED = List.of(SET_ASIDE, TAG);

    private static final String SPACE = " ";

    /**
     * Renders the document and gives the text a reader reads in it.
     *
     * @return the rendered text, with the markup and the set-aside content dropped
     */
    public String visible() {
        String shown = new AsciidoctorEngine().converted(this.source().text(), options());
        for (Pattern dropped : DROPPED) {
            shown = dropped.matcher(shown).replaceAll(SPACE);
        }
        return shown;
    }

    private static Options options() {
        return Options.builder().safe(SafeMode.SAFE).standalone(false).build();
    }
}
