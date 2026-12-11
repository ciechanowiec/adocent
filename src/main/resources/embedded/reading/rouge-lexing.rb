# Lexes code and reads the styles of a theme with the Rouge adapter that highlights the code of a page,
# for the DOCX writer, which sets code outside any rendering. The code is lexed by the lexer a page picks
# for its language, and code a page would set as plain text, or code of no token at all, is told plain,
# so every request is answered. A theme the page does not know is read as the theme the page falls
# back to. The request comes from the Java side, handed over as a document attribute, and so do the
# answers. The runtime is shared, so a parse carrying no request is read as it always is, and so is a
# document that sets an attribute of the same name itself, since only a request object of the Java side
# is answered.
class AdocentRougeLexing < Asciidoctor::Extensions::Treeprocessor
  def process(document)
    lexing = document.attr 'adocent-code-lexing'
    reading = document.attr 'adocent-theme-reading'
    lexed document, lexing if lexing.is_a? Java::EuCiechanowiecAdocentDocumentEngine::CodeLexing
    themed document, reading if reading.is_a? Java::EuCiechanowiecAdocentDocumentEngine::ThemeReading
    document
  end

  def lexed(document, lexing)
    adapter = highlighter document
    code = lexing.code
    lexer = adapter.create_lexer document, code, lexing.language, {}
    told = !lexer.is_a?(::Rouge::Lexers::PlainText) && tokens(lexer, code, lexing)
    lexing.plain.run unless told
  end

  def tokens(lexer, code, lexing)
    told = false
    lexer.lex(code) do |token, text|
      told = true
      lexing.tokens.accept token.qualname, text
    end
    told
  end

  def themed(document, reading)
    highlighter document
    theme = ::Rouge::Theme.find(reading.theme) || ::Rouge::Theme.find(adapter_default)
    reading.tokens.each do |name|
      token = ::Rouge::Token[name]
      raise %(Rouge knows no token #{name}) if token.nil?

      reading.rules.accept name, theme.get_style(token).rendered_rules.to_a.join(';')
    end
  end

  def highlighter(document)
    adapter = document.syntax_highlighter
    raise 'The Rouge highlighter is unavailable' unless adapter && adapter.name == 'rouge' && adapter.highlight?

    adapter
  end

  def adapter_default
    Asciidoctor::SyntaxHighlighter::RougeAdapter::DEFAULT_STYLE
  end
end
