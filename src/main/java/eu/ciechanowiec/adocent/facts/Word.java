package eu.ciechanowiec.adocent.facts;

/**
 * One word of author wording, placed where its author wrote it.
 *
 * <p>A word is a run of letters and digits, and an apostrophe or a hyphen standing between two such
 * runs joins them into one word, so {@code don't} and {@code e-mail} are one word each. Markup never
 * yields a word, because words are read out of the same author-wording view the built-in wording
 * rules read. The span covers the word alone and never runs over two lines, so a finding raised
 * against a word points at exactly its characters.
 *
 * @param text the word, as written
 * @param span the place in the sources the word was written at, its end column naming the last
 *             character of the word
 */
public record Word(String text, SourceSpan span) implements DocumentElement {
}
