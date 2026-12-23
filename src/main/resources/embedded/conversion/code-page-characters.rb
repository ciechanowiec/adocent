# Each piece of text the PDF backend draws is encoded for the fonts of the PDF, and the first font it tries
# for every character is one that holds the characters of a single-byte code page. It asks whether that
# code page has the character by encoding it, and learns that it has not by catching the error the
# encoding raises. Raising an error collects the whole stack of calls, which is deep while a document is
# drawn, so every Polish letter and every arrow cost far more than the drawing of it, and a document in
# Polish spent half of its conversion there.
#
# Whether a code page has a character never changes, so each font remembers the answer for every character
# it has been asked about, a character the code page lacks included.
module AdocentCodePageCharacters
  def from_unicode character
    known = (@adocent_codes ||= {})
    known.fetch(character) { known[character] = super }
  end
end

TTFunk::Subset::CodePage.prepend AdocentCodePageCharacters
