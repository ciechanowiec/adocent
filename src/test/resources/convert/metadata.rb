require 'pdf/reader'
require 'json'

reader = PDF::Reader.new(File.join(__dir__, 'document.pdf'))
result = {info: reader.info, text: reader.pages.map(&:text).join("\n")}
File.write(File.join(__dir__, 'metadata.json'), JSON.generate(result))
