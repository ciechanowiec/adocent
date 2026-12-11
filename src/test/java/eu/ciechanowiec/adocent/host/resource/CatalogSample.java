package eu.ciechanowiec.adocent.host.resource;

import tools.jackson.databind.JsonNode;

/**
 * Catalog samples read through the production schema boundary without reversing package dependencies.
 *
 * @param name the catalog whose contract applies to the sample
 */
public record CatalogSample(String name) {

    /**
     * Reads the packaged sample through its actual runtime reader.
     *
     * @return the validated catalog
     */
    public JsonNode parsed() {
        return new CarriedJson(this.name()).parsed();
    }

    /**
     * Reads supplied catalog data through the production schema and numeric parser.
     *
     * @param text the candidate catalog text
     * @return the validated value
     */
    public JsonNode parsed(String text) {
        return new CarriedJson(this.name()).parsed(text);
    }

    /**
     * Reads an altered sample through the same validation as the packaged catalog.
     *
     * @param text the candidate catalog text
     */
    public void validate(String text) {
        new CarriedJson(this.name()).parsed(text);
    }
}
