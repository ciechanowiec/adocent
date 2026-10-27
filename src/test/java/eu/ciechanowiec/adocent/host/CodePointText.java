package eu.ciechanowiec.adocent.host;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.params.converter.ArgumentConversionException;
import org.junit.jupiter.params.converter.ArgumentConverter;

/**
 * Visible code-point notation in a fixture becomes the actual characters before its assertions run.
 */
public final class CodePointText implements ArgumentConverter {

    private static final Pattern POINT = Pattern.compile("\\[U\\+([0-9A-Fa-f]{4,6})]");

    private static final int RADIX = 16;

    @Override
    public Object convert(@Nullable Object source, ParameterContext context) {
        if (!String.class.equals(context.getParameter().getType())) {
            throw new ArgumentConversionException("A code-point fixture requires a string argument");
        }
        return Optional.ofNullable(source).map(Object::toString).map(CodePointText::decoded)
            .orElseThrow(() -> new ArgumentConversionException("A code-point fixture requires text"));
    }

    /**
     * Replaces each visible marker with its exact character, including supplementary code points.
     *
     * @param sample fixture text whose markers have the form [U+XXXX]
     * @return the actual text supplied to the component under test
     */
    public static String decoded(String sample) {
        return POINT.matcher(sample).replaceAll(
            match -> Matcher.quoteReplacement(Character.toString(Integer.parseInt(match.group(1), RADIX)))
        );
    }
}
