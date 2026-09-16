# Expose the production numeral through a paragraph so Java can assert its text
# without replacing the counter or depending on a host Ruby installation.
Asciidoctor::Extensions.register do
  treeprocessor do
    process do |document|
      if (style = document.attr 'counter-style')
        ordinal = (document.attr 'counter-value').to_i
        document.blocks.first.lines = [AdocentListNumeral.new(style, ordinal).text]
      end
      nil
    end
  end
end
