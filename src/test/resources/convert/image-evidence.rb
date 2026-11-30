require 'pdf/reader'
require 'json'
require 'digest'

# Everything a reader of a PDF sees, read from each PDF beside this script, so a
# rewritten PDF can be compared with the one it was written from. A picture is
# described by its decoded samples, which the row filtering and the compression
# level of its stream do not change, and also by its stored bytes and their
# length, which they do.

# pdf-reader undoes the PNG row filters of a picture by keeping every decoded
# pixel as an array of its own, which holds the largest drawn picture in more
# memory than the heap the whole test run shares. The same filters are undone
# here a row at a time, keeping only the row above, with the arithmetic of that
# reading, so the samples decoded are the ones it decodes.
module RowByRowPredictor
  private

  def png_depredict data
    return data if @options[:Predictor].to_i < 10
    step = @options[:Colors] || 1
    above = []
    data.bytes.each_slice(step * @options[:Columns] + 1).map do |filter, *row|
      above = unfiltered filter, row, above, step
      row.pack 'C*'
    end.join
  end

  def unfiltered filter, row, above, step
    row.each_index do |index|
      left = index < step ? 0 : row[index - step]
      upper = above[index] || 0
      corner = index < step ? 0 : above[index - step] || 0
      row[index] = (row[index] + predicted(filter, left, upper, corner)) % 256
    end
    row
  end

  def predicted filter, left, upper, corner
    case filter
    when 0 then 0
    when 1 then left
    when 2 then upper
    when 3 then (left + upper) / 2
    when 4 then paeth left, upper, corner
    else raise PDF::Reader::MalformedPDFError, "Invalid filter algorithm #{filter}"
    end
  end

  def paeth left, upper, corner
    estimate = left + upper - corner
    from_left = (estimate - left).abs
    from_upper = (estimate - upper).abs
    from_corner = (estimate - corner).abs
    return left if from_left <= from_upper && from_left <= from_corner
    from_upper <= from_corner ? upper : corner
  end
end

PDF::Reader::Filter::Depredict.prepend RowByRowPredictor

# A text string of a PDF is UTF-16 when it opens with a byte order mark, and
# PDFDocEncoding otherwise, whose printable ASCII range is all the fixture uses.
def text value
  bytes = value.to_s.b
  return bytes.byteslice(2..).force_encoding('UTF-16BE').encode('UTF-8') if bytes.start_with? "\xFE\xFF".b
  bytes.force_encoding('UTF-8').scrub
end

def picture objects, stream
  dictionary = stream.hash
  mask = objects.deref dictionary[:SMask]
  {
    width: dictionary[:Width], height: dictionary[:Height],
    bits: dictionary[:BitsPerComponent], colors: dictionary[:ColorSpace].to_s,
    filter: Array(dictionary[:Filter]).map(&:to_s), parameters: dictionary[:DecodeParms].to_s,
    decoded: Digest::SHA256.hexdigest(stream.unfiltered_data),
    stored: Digest::SHA256.hexdigest(stream.data), length: stream.data.bytesize,
    mask: mask && picture(objects, mask)
  }
end

def outline objects, reference
  titles = []
  node = objects.deref reference
  while node
    titles << text(node[:Title])
    titles.concat outline(objects, node[:First]) if node[:First]
    node = objects.deref node[:Next]
  end
  titles
end

def destinations objects, reference
  node = objects.deref reference
  return [] unless node
  names = (node[:Names] || []).each_slice(2).map { |name, _| text name }
  names + (node[:Kids] || []).flat_map { |child| destinations objects, child }
end

def link objects, annotation
  value = objects.deref annotation
  action = objects.deref value[:A]
  { destination: text(value[:Dest]), uri: action && text(action[:URI]), rectangle: value[:Rect] }
end

evidence = Dir.glob(File.join(__dir__, '*.pdf')).sort.to_h do |file|
  reader = PDF::Reader.new file
  objects = reader.objects
  catalog = objects.deref objects.trailer[:Root]
  names = objects.deref catalog[:Names]
  outlines = objects.deref catalog[:Outlines]
  pages = reader.pages.map do |page|
    pictures = page.xobjects.select { |_, stream| stream.hash[:Subtype] == :Image }
    {
      text: page.text,
      pictures: pictures.map { |_, stream| picture objects, stream },
      links: (objects.deref(page.attributes[:Annots]) || []).map { |annotation| link objects, annotation }
    }
  end
  [File.basename(file), {
    version: reader.pdf_version.to_s, title: text(reader.info[:Title]), producer: text(reader.info[:Producer]),
    outline: outlines ? outline(objects, outlines[:First]) : [],
    destinations: names ? destinations(objects, names[:Dests]) : [],
    pages: pages
  }]
end
File.write File.join(__dir__, 'image-evidence.json'), JSON.generate(evidence)
