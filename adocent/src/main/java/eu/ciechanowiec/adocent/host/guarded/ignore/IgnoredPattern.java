package eu.ciechanowiec.adocent.host.guarded.ignore;

/**
 * One pattern every adocent project has Git ignore, and a path it ignores.
 *
 * @param pattern the {@code .gitignore} line that ignores the path
 * @param probe   a path the pattern ignores, relative to the project repository root
 */
public record IgnoredPattern(String pattern, String probe) {
}
