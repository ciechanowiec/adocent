# Asciidoctor finds a bare address, one written without square brackets, after it has turned every
# special character into a character reference, so an address ending in a placeholder such as <id>
# ends in the reference of its closing bracket. The converter reads the semicolon closing that
# reference as punctuation after the address and moves it out of the link. The link is then left with
# half a reference: a browser shows the semicolon after it, the PDF converter prints the markup of the
# link as text, and the DocBook a DOCX is written from is no XML any more.
#
# The pattern that finds an address is replaced here by one that reads a character reference as the
# one character it stands for. An address may end in a bracket or an ampersand written that way, and
# the semicolon stays with it. It never ends in a numeric reference, which is what typographic
# punctuation such as an ellipsis has become by then, so that punctuation stays after the link as a
# full stop does. A semicolon the author wrote after an address is moved out of the link as before.
#
# Only the last alternative of the pattern reads a bare address, and only that one is replaced. An
# Asciidoctor whose pattern no longer ends that way stops the start rather than losing the repair.
module AdocentBareAddresses
  WRITTEN = '([^\s\[\]<]*([^\s,.?!\[\]<\)])))'
  REFERENCE = '&(?:[a-z]+|#\d+);'
  READ = "((?>#{REFERENCE}|[^\\s\\[\\]<])*(&(?:lt|gt|amp);|(?!#{REFERENCE})[^\\s,.?!\\[\\]<\\)])))"

  def self.repaired pattern
    source = pattern.source
    raise %(Asciidoctor reads a bare address by a pattern adocent does not know: #{source}) unless source.end_with? WRITTEN
    ::Regexp.new (source.delete_suffix WRITTEN) + READ, pattern.options
  end
end

adocent_link_pattern = Asciidoctor.send :remove_const, :InlineLinkRx
Asciidoctor.const_set :InlineLinkRx, (AdocentBareAddresses.repaired adocent_link_pattern)
