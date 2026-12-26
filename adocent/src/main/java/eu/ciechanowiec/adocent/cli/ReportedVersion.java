package eu.ciechanowiec.adocent.cli;

import eu.ciechanowiec.adocent.host.resource.JarVersion;
import picocli.CommandLine.IVersionProvider;

/**
 * What the version option of the root writes.
 *
 * <p>The option and the version command answer the same question, so they answer it with the same
 * line rather than each composing its own. What the two differ in is only where the answer is asked
 * for: the option is read by the parser before any command exists, and the command is one.
 */
record ReportedVersion() implements IVersionProvider {

    @Override
    public String[] getVersion() {
        return new String[] {new JarVersion().reported()};
    }
}
