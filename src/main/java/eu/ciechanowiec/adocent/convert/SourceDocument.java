package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.host.SafePath;
import java.io.File;

/**
 * The document a conversion reads, in the shape the conversion tools ask for it.
 *
 * <p>Every one of the three tools is handed a file and a directory rather than a text, because each
 * of them resolves the relative targets of a document itself and does that against the directory the
 * document sits in. Handing over the file the person named therefore keeps the includes, the images
 * and the built-in attributes of a document reading exactly as they read outside adocent.
 *
 * @param path the document to convert
 */
record SourceDocument(SafePath path) {

    File file() {
        return this.path().value().toFile();
    }

    /*
     * The directory of the document. Resolving nothing against a path gives the path itself, so
     * resolving nothing beside the document gives the directory the document is beside.
     */
    File directory() {
        return this.path().value().resolveSibling("").toFile();
    }
}
