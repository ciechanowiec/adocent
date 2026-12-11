/**
 * The rules that read the bibliography of a document against the sources it archives.
 *
 * <p>A citation rule reads the notation a claim is attached to its sources with. A source rule reads what
 * the sources themselves are: the fields that identify an artifact, the file archived under {@code
 * .adocent/resources/sources/}, the wording that file carries, and the Git state that pins its bytes. The
 * rules therefore reach outside the document, which is why they are the only rules given the project
 * repository to reach out with.
 *
 * <p>The rules of the source group and the evidence they share are kept here, gathered once per document.
 * The sub-packages hold what that evidence is read with: the entries, the archived files of each format,
 * the quotes, and version control. The package also offers the authored characters of source entries that
 * other rule groups read, and the JPEG 2000 reader the runtime finds by its service name.
 */
@NullMarked
package eu.ciechanowiec.adocent.rule.source;

import org.jspecify.annotations.NullMarked;
