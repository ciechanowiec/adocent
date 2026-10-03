require 'pdf/reader'
require 'json'

# Marked content lets measurements distinguish note glyphs from body and footer
# glyphs even when a broken layout paints those regions on top of one another.
class FootnoteText < PDF::Reader::PageTextReceiver
  attr_reader :notes

  def initialize
    @notes = []
    @marked = []
  end

  def begin_marked_content name
    @marked << name
  end

  def begin_marked_content_with_pl name, properties
    begin_marked_content name
  end

  def end_marked_content
    @marked.pop
  end

  def internal_show_text string
    start = @characters.length
    super
    if @marked.include? :AdocentFootnotes
      drawn = @characters.drop start
      unless drawn.empty?
        @notes << { text: drawn.map(&:text).join, bottom: drawn.map(&:y).min,
                    top: drawn.map { |glyph| glyph.y + glyph.font_size }.max }
      end
    end
  end
end

reader = PDF::Reader.new File.join(__dir__, 'notes.pdf')
objects = reader.objects
catalog = objects.deref objects.trailer[:Root]
references = objects.page_references
names = objects.deref catalog[:Names]
destinations = {}
walk = lambda do |reference|
  node = objects.deref reference
  next unless node
  (node[:Names] || []).each_slice(2) do |name, target|
    value = objects.deref target
    value = value[:D] if value.is_a? Hash
    destinations[name] = { page: references.index(value[0]) + 1, x: value[2], y: value[3] }
  end
  (node[:Kids] || []).each { |child| walk.call child }
end
walk.call names[:Dests] if names
pages = reader.pages.map do |page|
  filters = Array(objects.deref(page.attributes[:Contents])).flat_map do |content|
    Array(objects.deref(content).hash[:Filter])
  end
  receiver = FootnoteText.new
  page.walk receiver
  links = (objects.deref(page.attributes[:Annots]) || []).filter_map do |annotation|
    value = objects.deref annotation
    next unless value[:Dest]
    { target: value[:Dest], rectangle: value[:Rect] }
  end
  labels = links.select { |link| link[:target].to_s.start_with? '_footnoteref_' }.map { |link| link[:rectangle] }
  grouped = receiver.runs(merge: false).group_by { |glyph| [glyph.font_size, glyph.y.round(3)] }
  lines = grouped.map do |(size, baseline), glyphs|
    ordered = glyphs.sort_by(&:x)
    full_text = ordered.map(&:text).join
    rectangles = labels.select { |rectangle| baseline >= rectangle[1] && baseline <= rectangle[3] }
    prefix = full_text[/\A\[\d+\]/]
    ordered = ordered.drop(prefix.length) if prefix && !rectangles.empty?
    next if ordered.empty?
    { text: ordered.map(&:text).join, full_text: full_text, x: ordered.first.x, y: baseline,
      right: ordered.map(&:endx).max, size: size }
  end.compact
  { text: page.text, filters: filters, lines: lines, runs: receiver.runs.map { |run|
      { text: run.text, x: run.x, y: run.y, right: run.endx, size: run.font_size }
    }, links: links, notes: receiver.notes }
end
File.write File.join(__dir__, 'footnote-evidence.json'),
  JSON.generate({ destinations: destinations, pages: pages, passes: reader.info[:AdocentFootnotePasses] })
