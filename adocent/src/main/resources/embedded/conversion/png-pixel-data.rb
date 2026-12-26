# The PDF backend reads a PNG picture by inflating all of its pixel data as soon as it opens the file,
# and it keeps what it inflated until the whole document is written: once in the picture it remembers,
# so that a second use of the same file embeds nothing again, and once more in the stream of the PDF,
# which it deflates again only as it writes the file. A drawing exported at a high resolution inflates
# to tens of megabytes, so a document showing a few dozen of them held gigabytes of samples that the
# conversion never changes, and a conversion that fitted its memory before stopped short of it.
#
# The pixel data of a PNG picture without transparency data in it is already what a PDF stream of that
# picture holds: a zlib stream of the rows, each opened by the PNG filter it was saved with, which the
# FlateDecode filter with predictor 15 that the backend declares for it reads as it is. Such a picture
# keeps the pixel data stored in its file in place of the samples, and the stream it is written into
# carries those stored bytes unchanged under the filter the backend declared. The backend still inflates
# the data once as it opens the picture, which proves that the data inflates and reports a broken file
# where it reported one before, and what it inflated is let go as soon as that is done.
#
# A picture whose transparency is an alpha channel, or a palette with transparent entries, is split
# into its colors and a mask, which takes the samples, so such a picture is read and written as the
# backend reads and writes it. A gray or color picture with one transparent color carries that color
# in the dictionary of its stream rather than in its pixel data, so it keeps its stored pixel data too.

# Inflating the pixel data and splitting it pixel by pixel took most of the time a document full of large
# pictures is drawn in, so both are done by Java. A picture the Java library cannot inflate raises the
# error the Ruby library raises for one, which is what a broken file was reported with before.

# The Java class that inflates the pixel data of a picture and takes its colors and its opacity apart.
ADOCENT_PNG_SAMPLES = JavaUtilities.get_proxy_class 'eu.ciechanowiec.adocent.convert.pdf.PngSamples'

# The zlib library as the PNG reader of the backend names it, which inflates with the Java library.
module Prawn::Images
  class PNG
    module Zlib
      module Inflate
        def self.inflate data
          String.from_java_bytes ADOCENT_PNG_SAMPLES.inflated data.to_java_bytes
        rescue Java::JavaIo::IOException => e
          raise ::Zlib::DataError, e.message
        end
      end
    end
  end
end

# A stream whose bytes are already encoded with the filters it declares, and are written as they are.
class AdocentEncodedStream < PDF::Core::Stream
  def initialize encoded, filters
    super encoded
    @filters = filters
  end

  def filtered_stream
    @stream
  end
end

module AdocentStoredPngData
  SIGNATURE = 8
  FIELD = 4
  PIXEL_DATA = 'IDAT'
  END_OF_FILE = 'IEND'

  def initialize data
    super
    @img_data = adocent_stored_pixel_data(data).freeze unless alpha_channel?
  end

  def build_pdf_object document
    picture = super
    picture.stream = AdocentEncodedStream.new img_data, picture.stream.filters unless alpha_channel?
    picture
  end

  # Takes the opacity of every pixel out of the rows, leaving the rows of its colors.
  def split_image_data
    samples = ADOCENT_PNG_SAMPLES.new @img_data.to_java_bytes, width,
      colors * bits / 8, bits / 8
    @alpha_channel = String.from_java_bytes samples.opacity
    @img_data = String.from_java_bytes samples.colors
  end

  # The pixel data of the file as it is stored: the data of every IDAT chunk, in order, joined.
  # Each chunk is its length, its type, its data and a checksum, and the backend has already read
  # the same chunks, so the file is known to hold them.
  def adocent_stored_pixel_data data
    stored = String.new encoding: Encoding::BINARY
    offset = SIGNATURE
    loop do
      length = (data.byteslice offset, FIELD).unpack1 'N'
      type = data.byteslice offset + FIELD, FIELD
      stored << (data.byteslice offset + 2 * FIELD, length) if type == PIXEL_DATA
      break if type == END_OF_FILE
      offset += 3 * FIELD + length
    end
    stored
  end
end

Prawn::Images::PNG.prepend AdocentStoredPngData
