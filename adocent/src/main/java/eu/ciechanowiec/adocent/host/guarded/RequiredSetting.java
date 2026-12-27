package eu.ciechanowiec.adocent.host.guarded;

import java.util.List;

/**
 * One setting a representative path has to have.
 *
 * @param path     the path, relative to the project root, which need not exist
 * @param name     the name of the setting
 * @param accepted every value that has the effect adocent needs
 */
record RequiredSetting(String path, String name, List<String> accepted) {

    RequiredSetting {
        accepted = List.copyOf(accepted);
    }

    boolean metBy(String value) {
        return this.accepted.contains(value);
    }

    /**
     * Says what the path has instead of what it needs.
     *
     * @param value the value the path has
     * @return the clause a diagnostic is built around
     */
    String unmetBy(String value) {
        return "the setting %s of %s is %s rather than %s".formatted(
            this.name(), this.path(), value, String.join(" or ", this.accepted)
        );
    }
}
