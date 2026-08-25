package eu.ciechanowiec.adocent.container;

import eu.ciechanowiec.adocent.host.SafePath;
import java.util.List;

/**
 * A public command stated the way it is handed to the copy of adocent inside the container.
 *
 * <p>Every path the command names is a verified path rather than written text, so a command that
 * exists is one whose inputs already passed project path safety. That is the whole of the guarantee
 * the specification asks for before a container starts: the mounted path and every input path are
 * checked, and no unchecked path can reach this type at all.
 *
 * @param name    the name of the public command, such as {@code lint}
 * @param inputs  the input paths the command names, in the order it names them
 * @param options the remaining arguments of the command, in the order they were written
 */
public record ContainerCommand(String name, List<SafePath> inputs, List<String> options) {

    /**
     * Copies both argument lists so that the command adocent runs is the one it was given.
     */
    public ContainerCommand {
        inputs = List.copyOf(inputs);
        options = List.copyOf(options);
    }

    /**
     * Names a command that takes neither an input path nor a further argument.
     *
     * @param name the name of the public command
     */
    public ContainerCommand(String name) {
        this(name, List.of(), List.of());
    }

    @Override
    public List<SafePath> inputs() {
        return List.copyOf(this.inputs);
    }

    @Override
    public List<String> options() {
        return List.copyOf(this.options);
    }
}
