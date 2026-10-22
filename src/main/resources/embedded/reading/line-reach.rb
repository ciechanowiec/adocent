# Records the number of every line a parse keeps after its conditionals. The reader decides a
# conditional as it reaches it, against the attributes set by then, so the lines are recorded while
# the whole document is parsed rather than by reading the lines ahead of the parse. A line the reader
# processes and keeps is recorded, while a conditional directive and a line a conditional skips are
# not. A single-line conditional that holds hands its text back in place of its line, and the reader
# does not process a line handed back, so the replacement is recorded where it is made. The record
# goes to the Java side, handed over as a document attribute. The runtime is shared, so a parse
# carrying no such attribute is read as it always is.
module AdocentReachedLines
  def replace_next_line(replacement)
    @adocent_reached.accept @lineno
    super
  end

  private

  def process_line(line)
    processed = super
    @adocent_reached.accept @lineno unless processed.nil?
    processed
  end
end

class AdocentLineReach < Asciidoctor::Extensions::Preprocessor
  def process(document, reader)
    reached = document.attr 'adocent-line-reach'
    unless reached.nil?
      reader.instance_variable_set :@adocent_reached, reached
      reader.singleton_class.prepend AdocentReachedLines
    end
    reader
  end
end
