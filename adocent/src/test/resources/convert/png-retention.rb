require 'json'

# How many bytes of pixel data the PDF backend holds for each PNG picture beside
# this script once it has opened the picture, by the name of its file. The backend
# keeps what it holds here for as long as it converts the document showing it.
held = Dir.glob(File.join(__dir__, '*.png')).sort.to_h do |file|
  [File.basename(file), (Prawn::Images::PNG.new File.binread file).img_data.bytesize]
end
File.write File.join(__dir__, 'png-retention.json'), JSON.generate(held)
