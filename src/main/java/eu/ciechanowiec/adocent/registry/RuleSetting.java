package eu.ciechanowiec.adocent.registry;

import eu.ciechanowiec.adocent.facts.Language;

/**
 * The one setting a rule declares, together with the value it takes when nothing configures it.
 *
 * <p>A setting is a positive integer or a Boolean policy choice. A default can differ by language, which is why the
 * two are held apart: the readability index, for one, allows a higher figure in Polish than in
 * English.
 *
 * @param name    the setting name a configuration entry has to use
 * @param english the built-in value for an English document
 * @param polish  the built-in value for a Polish document
 */
public record RuleSetting(String name, SettingValue english, SettingValue polish) {

    /**
     * Gives the JSON type shared by the defaults and configured values.
     *
     * @return integer or boolean
     */
    public String type() {
        return this.english() instanceof SettingValue.Flag ? "boolean" : "integer";
    }

    /**
     * Gives the built-in value for one language.
     *
     * @param language the language of the document
     * @return the built-in value of the setting for that language
     */
    public SettingValue builtInFor(Language language) {
        return language == Language.POLISH ? this.polish : this.english;
    }
}
