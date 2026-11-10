# The PDF converter reads the inline markup of a block with a Treetop parser, and that parser asks
# whether the next character is ordinary text by matching a pattern against everything from that
# character to the end of the input. JRuby answers each such question by first counting the
# characters of the whole remainder, so a block holding characters outside the ASCII range is read
# in time that grows with the square of its length. A listing of a few thousand lines of Polish
# wording spent most of a conversion there.
#
# Every pattern the grammar matches this way is a single character class anchored at the start of
# the remainder, so it matches the next character or nothing. The parser here splits its input into
# characters once and matches the same pattern against that one character, which asks the same
# question without measuring the rest. A literal terminal is compared with as many characters as it
# has. A pattern of any other shape is still answered the way the parser answers it.
module AdocentMarkupParsing
  SINGLE_CHARACTER = /\A\\A\[(?:[^\]\\]|\\.)*\]\z/

  def prepare_to_parse input
    @adocent_characters = input.chars
    super
  end

  def has_terminal? terminal, mode, index
    if mode == :regexp && adocent_single_character?(terminal)
      (character = @adocent_characters[index]) && (terminal.match? character) && 1
    elsif mode == false
      @adocent_characters[index, terminal.size]&.join == terminal && terminal.size
    else
      super
    end
  end

  def adocent_single_character? terminal
    (@adocent_single_character ||= {}.compare_by_identity).fetch(terminal) do
      @adocent_single_character[terminal] = SINGLE_CHARACTER.match? terminal.source
    end
  end
end

Asciidoctor::PDF::FormattedText::MarkupParser.prepend AdocentMarkupParsing
