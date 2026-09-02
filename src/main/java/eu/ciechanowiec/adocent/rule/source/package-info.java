/**
 * The rules that read the bibliography of a document against the sources it archives.
 *
 * <p>A citation rule reads the notation a claim is attached to its sources with. A source rule reads
 * what the sources themselves are: the fields that identify an artifact, the file archived under
 * {@code .adocent/resources/sources/}, the wording that file carries, and the Git state that pins
 * its bytes. The rules therefore reach outside the document, which is why they are the only rules
 * given the project repository to reach out with.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.source;

import org.jspecify.annotations.NullMarked;
