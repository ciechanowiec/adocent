package eu.ciechanowiec.adocent.facts.parse;

import eu.ciechanowiec.adocent.facts.SourceSpan;

/**
 * A native description-list term whose text and delimiter match the original source.
 *
 * @param text      the native term's unconverted source
 * @param position  its one-based line in the expanded document
 * @param delimiter the first colon of its delimiter in the original physical file
 */
public record DescriptionTerm(String text, int position, SourceSpan delimiter) {
}
