package eu.ciechanowiec.adocent.document.language;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Path;

/**
 * The language one document is read and checked in.
 *
 * <p>The filename settles the language, and nothing inside the document overrides it. A file whose
 * name ends in {@code .pl.adoc} is Polish, and every other file carries the language the
 * configuration states as the default, so an English project holding one Polish appendix needs no
 * setting of its own for that appendix.
 *
 * @param input    the path of the input file
 * @param fallback the language a file that does not name one is read in
 */
public record DocumentLanguage(Path input, Language fallback) {

    private static final String POLISH = ".pl.adoc";

    /**
     * Gives the language the document is read in.
     *
     * @return Polish when the filename names it, and the fallback language otherwise
     */
    public Language chosen() {
        return String.valueOf(this.input().getFileName()).endsWith(POLISH) ? Language.POLISH : this.fallback();
    }
}
