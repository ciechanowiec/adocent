package eu.ciechanowiec.adocent.rule.source.markup;

import java.util.Optional;

/**
 * One paragraph of a part of a document container, with what it names about itself that can make it a
 * heading.
 *
 * @param text  the text of the paragraph, as the part holds it
 * @param name  the text of the paragraph as a reader sees it, which the name of a heading is read from
 * @param style the paragraph style the paragraph names, when it names one
 * @param level the heading level the paragraph names for itself, counted from 1, or 0 when it names
 *              itself body text, and nothing when it names no level
 */
public record DocumentParagraph(String text, String name, Optional<String> style, Optional<Integer> level) {
}
