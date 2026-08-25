package eu.ciechanowiec.adocent.document;

import java.nio.file.Path;

/**
 * The place in the AsciiDoc sources that one element of the document was written at.
 *
 * <p>The path is stated relative to the root of the project repository, so a span reads the same
 * whatever directory a run was started from. The path is the path of the file the text was actually
 * written in rather than the file the run was pointed at, which is what lets a finding in an included
 * file name that file. The line and column numbers are one based and count the line as it stands in
 * that file, and the end column names the last character of the span rather than the one after it.
 *
 * @param path        the file the text was written in, relative to the project repository root
 * @param startLine   the one-based line the span starts on
 * @param startColumn the one-based column the span starts at
 * @param endLine     the one-based line the span ends on
 * @param endColumn   the one-based column of the last character of the span
 */
public record SourceSpan(Path path, int startLine, int startColumn, int endLine, int endColumn) {
}
