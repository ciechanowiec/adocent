package eu.ciechanowiec.adocent.host.guarded;

import java.util.List;
import java.util.Map;

/**
 * Reads which settings are in force, the way the program that applies them reads them.
 */
@FunctionalInterface
interface SettingReader {

    /**
     * The value of a setting nothing declares.
     */
    String UNSPECIFIED = "unspecified";

    /**
     * Reads the value each required setting has now.
     *
     * @param required the settings to read
     * @return the value of each, {@link #UNSPECIFIED} where nothing declares one
     */
    Map<RequiredSetting, String> values(List<RequiredSetting> required);
}
