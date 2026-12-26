package eu.ciechanowiec.adocent.rule.markup.inline;

import eu.ciechanowiec.adocent.facts.SourceSpan;

/**
 * The text and original bounds of a real numbered-item header.
 *
 * @param text       the phrase inside its bold marks
 * @param span       the complete bold phrase's source span
 * @param textColumn the first source column inside the opening bold marks
 */
record ParagraphHeader(String text, SourceSpan span, int textColumn, int position) {
}
