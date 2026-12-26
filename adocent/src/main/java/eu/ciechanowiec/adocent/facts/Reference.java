package eu.ciechanowiec.adocent.facts;

import java.util.Optional;

/**
 * A cross reference written in the sources, and whether it lands anywhere.
 *
 * <p>A reference resolves when the document declares an anchor carrying the identifier the reference
 * names. Resolution is settled while the document is read, so a rule reads the answer rather than
 * working it out again.
 *
 * @param target   the anchor identifier the reference names
 * @param linkText the wording the reference is written with, when it states one
 * @param resolved whether the document declares an anchor carrying that identifier
 * @param span     the place in the sources the reference was written at
 */
public record Reference(
    String target, Optional<String> linkText, boolean resolved, SourceSpan span
) implements DocumentElement {
}
