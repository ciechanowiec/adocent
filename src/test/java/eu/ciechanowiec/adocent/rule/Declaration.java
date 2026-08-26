package eu.ciechanowiec.adocent.rule;

import java.util.regex.Pattern;

/*
 * One line of the custom rule API, reduced to what a class file can also state. A parameter name is
 * dropped, because a class file compiled without -parameters keeps none, and a trailing separator is
 * dropped, because it belongs to the written document rather than to the declaration. What survives
 * is the part the written API and the loaded classes must agree on exactly.
 */
record Declaration(String written) {

    private static final Pattern NAMES = Pattern.compile("\\s+\\w+(?=\\s*[,)])");

    private static final Pattern SEPARATOR = Pattern.compile("[,;]$");

    String normalized() {
        String stated = SEPARATOR.matcher(this.written().strip()).replaceFirst("");
        return stated.indexOf('(') < 0 ? stated : NAMES.matcher(stated).replaceAll("");
    }
}
