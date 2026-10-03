package eu.ciechanowiec.adocent.convert;

/**
 * The source location one block of a preview rendering was converted from.
 *
 * <p>The block carries the mark as a role, so a page showing the rendering finds the block a source
 * line belongs to without knowing anything about how the block was written.
 *
 * @param path the file the block was written in, relative to the project repository root
 * @param line the one-based line the block starts at in that file
 */
public record PreviewMark(String path, int line) {
}
