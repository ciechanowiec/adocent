# Asciidoctor asks of the text before every cell separator whether it ends in a cell specification,
# with a pattern that starts with a run of blanks and is anchored only at its end. The regular
# expression engine of the Ruby runtime tries it from every position of a long run of blanks that
# ends in something else, and from each of them scans the rest of the run again, so a header cell
# holding twenty thousand spaces took most of a minute to read.
#
# A match that starts inside a run of blanks also matches from the start of that run, and the search
# tries the start first, so a match never starts right after a blank. The pattern here says so, which
# lets the search leave every later position of the run at once and finds every match it found before.
# It is built from the pattern Asciidoctor carries, so the specification it reads stays Asciidoctor's.
module Asciidoctor
  carried = remove_const :CellSpecEndRx
  CellSpecEndRx = Regexp.new %((?<![ \\t])#{carried.source}), carried.options
end
