package eu.ciechanowiec.adocent.cli;

import picocli.CommandLine.Help.Ansi;
import picocli.CommandLine.Help.ColorScheme;

/**
 * How a usage message is colored.
 *
 * <p>The scheme is written down rather than left to the default, because the default is what a
 * library chose and this is what adocent chose. A command name is what a reader is looking for in a
 * usage message, so it carries the strongest of these styles, and an option and its parameter are
 * told apart from each other so that a line naming both reads as two things rather than one.
 *
 * <p>Whether any of it is applied is decided by the terminal rather than here. The automatic
 * setting reads {@code NO_COLOR}, {@code CLICOLOR}, {@code CLICOLOR_FORCE} and {@code TERM}, and
 * writes plain text wherever the output is redirected, which is what keeps the JSON of a command
 * free of escape sequences however the run was started.
 */
final class UsageColors {

    ColorScheme scheme() {
        return new ColorScheme.Builder()
            .ansi(Ansi.AUTO)
            .commands(Ansi.Style.bold, Ansi.Style.fg_cyan)
            .options(Ansi.Style.fg_yellow)
            .parameters(Ansi.Style.fg_yellow)
            .optionParams(Ansi.Style.italic)
            .errors(Ansi.Style.fg_red, Ansi.Style.bold)
            .stackTraces(Ansi.Style.italic)
            .build();
    }
}
