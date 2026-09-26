package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/*
 * The custom rule API as the carried document states it, read back into the shape the loaded classes
 * are rendered into. A type is one block of lines: the comment lines describing it come first, the
 * first declaration line opens it and its last line closes it, and every declaration line between the
 * two is a member. A comment line describes and declares nothing, so it is left out of the members.
 */
record WrittenApi() {

    private static final String DECLARATIONS = "/rule/custom-rule-api.txt";

    private static final String BLOCKS = "\n\n";

    private static final String LINES = "\n";

    private static final String OPENS = " {";

    private static final String CLOSES = "}";

    private static final String COMMENT = "//";

    private static final Pattern COMPONENT_SEPARATOR = Pattern.compile(",\\s(?![^<]*>)");

    private static final Pattern COMPONENTS = Pattern.compile("^public record \\w+\\((.*)\\)");

    String text() {
        return new CarriedResource(DECLARATIONS).text().strip();
    }

    Map<String, Set<String>> types() {
        return this.blocks().stream()
            .map(WrittenApi::declared)
            .collect(Collectors.toUnmodifiableMap(WrittenApi::header, WrittenApi::members));
    }

    /*
     * Every type left without a description, and every record component its description does not
     * name as "//   component:", each written Type or Type.component.
     */
    Set<String> undescribed() {
        return this.blocks().stream().flatMap(block -> missing(block).stream())
            .collect(Collectors.toUnmodifiableSet());
    }

    private List<String[]> blocks() {
        return Arrays.stream(this.text().split(BLOCKS)).map(block -> block.split(LINES)).toList();
    }

    private static List<String> missing(String... block) {
        List<String> comments = Arrays.stream(block).filter(WrittenApi::comment).toList();
        String header = header(declared(block));
        String type = header.replaceFirst("^public (?:sealed )?(?:interface|record|enum) (\\w+).*$", "$1");
        if (comments.isEmpty()) {
            return List.of(type);
        }
        Matcher components = COMPONENTS.matcher(header);
        return components.find() ? Arrays.stream(COMPONENT_SEPARATOR.split(components.group(1)))
            .filter(component -> !component.isEmpty())
            .map(component -> component.substring(component.lastIndexOf(' ') + 1))
            .filter(name -> comments.stream().noneMatch(line -> line.startsWith("//   %s:".formatted(name))))
            .map(name -> "%s.%s".formatted(type, name))
            .toList() : List.of();
    }

    private static String[] declared(String... block) {
        return Arrays.stream(block).filter(line -> !comment(line)).toArray(String[]::new);
    }

    private static boolean comment(String line) {
        return line.strip().startsWith(COMMENT);
    }

    private static String header(String... block) {
        String opening = block[0];
        return opening.endsWith(OPENS) ? opening.substring(0, opening.length() - OPENS.length()) : opening;
    }

    private static Set<String> members(String... block) {
        List<String> stated = Arrays.asList(block).subList(1, block.length);
        return stated.stream()
            .filter(line -> !CLOSES.equals(line.strip()))
            .map(line -> new Declaration(line).normalized())
            .collect(Collectors.toUnmodifiableSet());
    }
}
