package com.caseintake.documents;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * The documents in one folder (not its subfolders). A document is identified by its file name without extension.
 * The pipeline reads the .txt; a document that exists only in another format is reported as unsupported.
 */
public class DocumentFolder {

    private static final String TEXT = ".txt";

    private final Path dir;

    public DocumentFolder(Path dir) {
        this.dir = dir;
    }

    public List<String> ids() {
        TreeSet<String> ids = new TreeSet<>();
        try (Stream<Path> files = Files.list(dir)) {
            files.filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.contains(".") && !name.startsWith("."))
                    .forEach(name -> ids.add(name.substring(0, name.lastIndexOf('.'))));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list documents in " + dir, e);
        }
        return List.copyOf(ids);
    }

    public Optional<SourceDocument> find(String id) {
        Path txt = dir.resolve(id + TEXT);
        if (Files.isRegularFile(txt)) {
            try {
                return Optional.of(SourceDocument.readable(id, Files.readString(txt, StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read " + txt, e);
            }
        }
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(name -> name.startsWith(id + "."))
                    .findFirst()
                    .map(name -> SourceDocument.unsupported(id,
                            "only " + name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT) + " is available"));
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list documents in " + dir, e);
        }
    }
}
