# Every path Asciidoctor resolves on its way to reading or writing a file passes through
# normalize_system_path: an include, an image embedded as a data URI, a style sheet read into the page,
# the source and the destination of a copied style sheet, a docinfo file and an image icon. A
# conversion hands the document the root of the project repository in the adocent-repository
# attribute, which the document cannot set or change, and every path resolved under it is then held to
# the rule the rest of adocent holds a path to: it stays inside the repository, or inside one of the
# directories adocent writes its own resources to, and passes through no symbolic link on the way.
#
# The check is made where the path is used rather than ahead of the conversion, so it sees the path
# the converter is about to read: attribute references filled in, attribute lists parsed, and every
# attribute the body of the document redefined. A document read without the attribute, as a lint reads
# one, is resolved exactly as before.
#
# A path that breaks the rule raises a SecurityError, which a converter does not catch as it catches an
# ordinary failure, so the conversion stops rather than going on without the file.
module AdocentRepositoryPaths
  REPOSITORY = 'adocent-repository'
  READABLE = 'adocent-readable'
  CARRIED = 'uri:classloader:'

  def self.verified document, path
    return path unless path.is_a?(::String) && (root = document.attributes[REPOSITORY])
    return path if path.start_with? CARRIED
    expanded = ::File.expand_path path
    roots = [root] + (document.attributes[READABLE] || '').split(::File::PATH_SEPARATOR)
    return path if roots.any? {|allowed| (within expanded, allowed) && (unlinked expanded, allowed) }
    raise ::SecurityError, %(Project path safety rejected #{expanded}, which leaves the project repository or passes through a symbolic link)
  end

  def self.within path, root
    [root, (::File.realpath root rescue root)].uniq.any? do |prefix|
      path == prefix || (path.start_with? %(#{prefix.chomp '/'}/))
    end
  end

  def self.unlinked path, root
    prefix = [root, (::File.realpath root rescue root)].find {|candidate| path == candidate || (path.start_with? %(#{candidate.chomp '/'}/)) }
    current = prefix.chomp '/'
    (path[prefix.length..] || '').split('/').reject(&:empty?).none? do |part|
      current = %(#{current}/#{part})
      ::File.symlink? current
    end
  end

  # The output directory and the output file are the two paths Asciidoctor resolves from the options
  # adocent passes rather than from the document, and it names both to_dir, so those two are left alone.
  OUTPUT = 'to_dir'

  module Resolution
    def normalize_system_path target, start = nil, jail = nil, opts = {}
      resolved = super
      opts[:target_name] == OUTPUT ? resolved : (AdocentRepositoryPaths.verified @document, resolved)
    end
  end
end

Asciidoctor::AbstractNode.prepend AdocentRepositoryPaths::Resolution
