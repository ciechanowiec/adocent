package eu.ciechanowiec.adocent.convert.rendering;

import eu.ciechanowiec.adocent.document.language.DocumentLanguage;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.term.RenderLabel;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.io.File;
import java.util.Map;

/**
 * The document a conversion reads, in the shape the conversion tools ask for it.
 *
 * <p>Every one of the three tools is handed a file and a directory rather than a text, because each
 * of them resolves the relative targets of a document itself and does that against the directory the
 * document sits in. Handing over the file the person named therefore keeps the includes, the images
 * and the built-in attributes of a document reading exactly as they read outside adocent.
 *
 * <p>A conversion profile hands its attributes to every tool alongside the file, so each of them
 * reads the conditionals of the document the way the profile decides them.
 *
 * @param path       the document to convert
 * @param language   the resolved document language
 * @param attributes the attributes of the conversion profile, none without a profile
 */
public record SourceDocument(SafePath path, Language language, Map<String, String> attributes) {

    /**
     * Keeps an unchangeable copy of the attributes.
     */
    public SourceDocument {
        attributes = Map.copyOf(attributes);
    }

    /**
     * Reads the document in the language it declares, English when it declares none.
     *
     * @param path the document to convert
     */
    public SourceDocument(SafePath path) {
        this(path, new DocumentLanguage(path.value(), Language.ENGLISH).chosen());
    }

    /**
     * Reads the document in the given language, without a conversion profile.
     *
     * @param path     the document to convert
     * @param language the resolved document language
     */
    public SourceDocument(SafePath path, Language language) {
        this(path, language, Map.of());
    }

    /**
     * Gives the attributes every rendering route starts from.
     *
     * @return the localized labels and the attributes of the conversion profile
     */
    public RenderingWording wording() {
        return new RenderingWording(this.language(), this.attributes());
    }

    /**
     * Gives the proofing locale understood by the DOCX writer.
     *
     * @return the document's language and its supported regional variant
     */
    public String languageTag() {
        return switch (this.language()) {
            case ENGLISH -> "en-US";
            case POLISH -> "pl-PL";
        };
    }

    /**
     * Gives the title of the table of contents the DOCX writer opens the document with.
     *
     * @return the title in the language of the document
     */
    public String contents() {
        return WordingCatalog.carried().text(RenderLabel.RENDER_TOC_TITLE, this.language());
    }

    /**
     * Gives the document as the file the conversion tools are handed.
     *
     * @return the file
     */
    public File file() {
        return this.path().value().toFile();
    }

    /**
     * The directory of the document. Resolving nothing against a path gives the path itself, so
     * resolving nothing beside the document gives the directory the document is beside.
     *
     * @return the directory the conversion tools resolve relative targets against
     */
    public File directory() {
        return this.path().value().resolveSibling("").toFile();
    }
}
