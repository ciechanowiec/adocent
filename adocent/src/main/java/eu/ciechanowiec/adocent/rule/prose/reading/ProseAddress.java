package eu.ciechanowiec.adocent.rule.prose.reading;

import java.nio.file.Path;

/**
 * One line of one file, named the way a finding names it.
 *
 * <p>Expanding an include directive puts lines of several files into one sequence, so the position
 * of a line in that sequence is not what identifies it. The file it was written in together with its
 * number inside that file is, which is what lets the stretches of body prose the parse reports be
 * looked up line by line.
 *
 * @param path   the file the line was written in, relative to the project repository root
 * @param number the one-based number of the line in that file
 */
public record ProseAddress(Path path, int number) {
}
