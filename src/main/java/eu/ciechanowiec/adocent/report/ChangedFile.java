package eu.ciechanowiec.adocent.report;

/**
 * One project file an initialization wrote.
 *
 * @param name   the path of the file, as the person who asked reads it
 * @param change what the run did to it, such as {@code created} or {@code updated}
 */
public record ChangedFile(String name, String change) {
}
