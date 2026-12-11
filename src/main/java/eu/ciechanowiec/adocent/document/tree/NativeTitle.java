package eu.ciechanowiec.adocent.document.tree;

/**
 * The source title retained by the native parser before inline rendering.
 *
 * @param text the original title, including inline markup and attribute references
 */
public record NativeTitle(String text) {
}
