package eu.ciechanowiec.adocent.host.guarded;

import java.util.BitSet;

/**
 * The file name pattern that heads a section of an {@code .editorconfig} file.
 *
 * <p>The pattern follows the EditorConfig specification, with one part left out: a range of numbers in
 * braces is read literally. Only the representative paths of the project-file catalog are ever matched, and
 * none of them has a number in its name.
 *
 * @param glob the pattern as the section heading holds it, without the brackets around it
 */
record EditorPattern(String glob) {

    /*
     * The length up to which the specification asks a program to accept a pattern. A longer one is read as
     * applying to no file, so a file made to keep a run busy cannot.
     */
    private static final int LONGEST = 1024;

    private static final String SEPARATOR = "/";

    /**
     * Says whether the section applies to a file.
     *
     * <p>A pattern with a separator names a path from the directory of its {@code .editorconfig} file, and
     * one without names a file in any directory below it.
     *
     * @param path the path of the file, relative to the directory of the {@code .editorconfig} file
     * @return whether the pattern matches the path
     */
    boolean matches(String path) {
        return this.glob().length() <= LONGEST && this.covers(SEPARATOR + path);
    }

    private boolean covers(String path) {
        String named = this.glob().startsWith(SEPARATOR) ? this.glob().substring(1) : this.glob();
        String rooted = (this.glob().contains(SEPARATOR) ? SEPARATOR : PatternWalk.ANY_DIRECTORIES) + named;
        BitSet start = new BitSet();
        start.set(0);
        return new PatternWalk(rooted, path).reached(0, rooted.length(), start).get(path.length());
    }
}
