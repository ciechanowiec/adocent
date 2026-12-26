# Error evidence comes from the selected Rouge adapter lexing the text that rendering gives it.
class AdocentHighlightErrors < Asciidoctor::Extensions::Treeprocessor
  def process(document)
    slot = 'adocent-highlight-error'
    document.find_by(context: :listing, traverse_documents: true).each do |node|
      node.set_attr slot, nil
      next unless node.style == 'source'
      # An earlier substitution would change the text before it reaches the highlighter.
      next unless node.subs.first == :highlight

      adapter = node.document.syntax_highlighter
      # The name comes first, because Asciidoctor loads the adapter class only for its own selection.
      next unless adapter && adapter.name == 'rouge'
      next unless adapter.instance_of?(Asciidoctor::SyntaxHighlighter::RougeAdapter)
      next unless adapter.highlight?

      # Rendering takes the callout marks out before highlighting and puts them back after it.
      text = node.source
      text = (node.send :extract_callouts, text).first if node.sub? :callouts
      lexer = adapter.create_lexer node, text, (node.attr 'language'), {}
      error = first_error lexer.lex(text)
      node.set_attr slot, error if error
    end
    document
  end

  def first_error(tokens)
    line = 0
    column = 0
    tokens.each do |token, value|
      return Java::EuCiechanowiecAdocentFactsParse::HighlightError.new(line, column) if token.qualname == 'Error'

      breaks = value.count "\n"
      if breaks.zero?
        column += value.length
      else
        line += breaks
        column = value.length - value.rindex("\n") - 1
      end
    end
    nil
  end
end
