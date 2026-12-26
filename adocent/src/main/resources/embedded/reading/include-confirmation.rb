# Answers every include directive the confirmation parse reaches with the lines adocent's expansion took
# for it. The answer comes from the Java side, handed over as a document attribute, so no file is read
# here. The runtime is shared, so the processor answers only the parse that carries the answer: the
# preprocessor notes, for the thread running each parse, whether that parse carries one, and a parse
# carrying none keeps the ordinary include processing.
class AdocentIncludeScope < Asciidoctor::Extensions::Preprocessor
  def process(document, reader)
    Thread.current[:adocent_include_answer] = document.attr 'adocent-include-answer'
    reader
  end
end

# Forgets the answer once the parse is over, so the thread does not keep it alive.
class AdocentIncludeScopeEnd < Asciidoctor::Extensions::Treeprocessor
  def process(document)
    Thread.current[:adocent_include_answer] = nil
    document
  end
end

class AdocentIncludeConfirmation < Asciidoctor::Extensions::IncludeProcessor
  def handles?(_target)
    !Thread.current[:adocent_include_answer].nil?
  end

  def process(_document, reader, _target, _attributes)
    answer = Thread.current[:adocent_include_answer]
    position = (reader.lineno - 1).to_s
    handed = answer.apply(reader.file.to_s, position).to_a
    reader.push_include handed[1], handed[0], handed[0], 1, {} unless handed.empty?
  end
end
