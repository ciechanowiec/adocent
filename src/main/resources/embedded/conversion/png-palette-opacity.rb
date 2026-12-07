# A PNG picture drawn from a palette with transparent entries stores, for every pixel, the number of its
# palette entry, and a table of how opaque each entry is. The PDF backend draws such a picture as its
# colors and a mask of the opacity of every pixel, and it built that mask from the rows as they are
# stored. A PNG row may be saved with a filter, which stores each number as its difference from the
# number to its left or above it, so the backend looked up the opacity of a difference rather than of an
# entry. It then declared the PNG filters on the mask as well, so a reader undid them a second time on
# opacities they were never applied to. Only a row saved without a filter came out right, and a palette
# of fewer than eight bits a pixel, whose rows the backend read as a byte a pixel, came out wrong in
# every row.
#
# The mask here is built from the entries themselves: the filter of each row is undone first, the
# numbers of a palette of fewer than eight bits a pixel are taken apart, and each pixel takes the
# opacity of its entry, or full opacity for an entry the table leaves out. The mask is written as one
# byte a pixel with no row filter, and is compressed as every other stream of the document is.
module AdocentPaletteOpacity
  OPAQUE = 0xFF
  BYTE_BITS = 8

  def generate_alpha_channel
    opacities = @transparency[:palette]
    stride = (width * bits + BYTE_BITS - 1) / BYTE_BITS
    above = Array.new stride, 0
    mask = String.new capacity: width * height, encoding: Encoding::BINARY
    height.times do |line|
      offset = line * (stride + 1)
      row = adocent_unfiltered (@img_data.getbyte offset), (@img_data.byteslice offset + 1, stride).bytes, above
      width.times {|pixel| mask << (opacities[adocent_entry row, pixel] || OPAQUE) }
      above = row
    end
    @alpha_channel = mask
  end

  def build_pdf_object document
    picture = super
    adocent_unfiltered_mask picture.data[:SMask] if color_type == 3 && alpha_channel?
    picture
  end

  def adocent_unfiltered_mask mask
    mask.data[:BitsPerComponent] = BYTE_BITS
    mask.stream = PDF::Core::Stream.new
    mask.stream << alpha_channel
    mask.stream.filters << :FlateDecode
  end

  # The number of the palette entry of one pixel of an unfiltered row, which takes a whole byte at eight
  # bits a pixel and a part of one below that, the leftmost pixel in the highest bits.
  def adocent_entry row, pixel
    position = pixel * bits
    shift = BYTE_BITS - bits - position % BYTE_BITS
    (row[position / BYTE_BITS] >> shift) & ((1 << bits) - 1)
  end

  # Undoes the PNG filter of one row of a palette picture, whose pixels the filters step over a byte at
  # a time, given the row above it already undone.
  def adocent_unfiltered filter, row, above
    row.each_index do |index|
      left = index.zero? ? 0 : row[index - 1]
      corner = index.zero? ? 0 : above[index - 1]
      row[index] = (row[index] + (adocent_predicted filter, left, above[index], corner)) & OPAQUE
    end
    row
  end

  def adocent_predicted filter, left, upper, corner
    case filter
    when 0 then 0
    when 1 then left
    when 2 then upper
    when 3 then (left + upper) / 2
    when 4 then adocent_paeth left, upper, corner
    else raise Prawn::Errors::UnsupportedImageType, "PNG uses an unsupported row filter #{filter}"
    end
  end

  def adocent_paeth left, upper, corner
    estimate = left + upper - corner
    from_left = (estimate - left).abs
    from_upper = (estimate - upper).abs
    from_corner = (estimate - corner).abs
    return left if from_left <= from_upper && from_left <= from_corner
    from_upper <= from_corner ? upper : corner
  end
end

Prawn::Images::PNG.prepend AdocentPaletteOpacity
