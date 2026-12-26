package eu.ciechanowiec.adocent.cli.citation;

import lombok.experimental.UtilityClass;

/**
 * The SHA-256 digest a written source entry records for its archived file.
 */
@UtilityClass
final class EntryDigest {

    static String recorded(String entry) {
        String recorded = entry.lines().filter(line -> line.startsWith("SHA-256::")).findFirst().orElseThrow();
        return recorded.substring(recorded.indexOf("`+") + 2, recorded.indexOf("+`"));
    }
}
