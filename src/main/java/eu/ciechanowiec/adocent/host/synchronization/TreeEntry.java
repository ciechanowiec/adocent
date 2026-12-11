package eu.ciechanowiec.adocent.host.synchronization;

/**
 * One entry of a drawn file tree.
 *
 * @param branches  the tree lines drawn before the name, which hang the entry from its directory
 * @param name      the file name of the entry
 * @param directory whether the entry is a directory
 * @param path      the path of the entry relative to the tree root, written with forward slashes
 */
public record TreeEntry(String branches, String name, boolean directory, String path) {
}
