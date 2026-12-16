package com.caseintake.documents;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

/**
 * The documents in a folder and its direct subfolders (for example documents/stretch/). A document is identified
 * by its file name without extension, which must be unique across those folders. The pipeline reads the .txt;
 * a document that exists only in another format is reported as unsupported.
 */
public class DocumentFolder {

    private static final String TEXT = ".txt";
    private static final int DEPTH = 2;

    private final Path dir;

    public DocumentFolder(Path dir) {
        this.dir = dir;
    }

    public List<String> ids() {
        return List.copyOf(index().keySet());
    }

    public Optional<SourceDocument> find(String id) {
        List<Path> files = index().get(id);
        if (files == null) {
            return Optional.empty();
        }
        Optional<Path> txt = files.stream().filter(p -> p.getFileName().toString().endsWith(TEXT)).findFirst();
        if (txt.isPresent()) {
            try {
                return Optional.of(SourceDocument.readable(id, Files.readString(txt.get(), StandardCharsets.UTF_8)));
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot read " + txt.get(), e);
            }
        }
        String name = files.get(0).getFileName().toString();
        return Optional.of(SourceDocument.unsupported(id,
                "only " + name.substring(name.lastIndexOf('.')).toLowerCase(Locale.ROOT) + " is available"));
    }

    /** Document id to its files, sorted by id. */
    private TreeMap<String, List<Path>> index() {
        TreeMap<String, List<Path>> byId = new TreeMap<>();
        try (Stream<Path> files = Files.walk(dir, DEPTH)) {
            files.filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.contains(".") && !name.startsWith(".");
                    })
                    .sorted()
                    .forEach(p -> {
                        String name = p.getFileName().toString();
                        String id = name.substring(0, name.lastIndexOf('.'));
                        List<Path> existing = byId.get(id);
                        if (existing != null && !existing.get(0).getParent().equals(p.getParent())) {
                            throw new IllegalStateException("Document id " + id + " appears in two folders: "
                                    + existing.get(0).getParent() + " and " + p.getParent());
                        }
                        byId.computeIfAbsent(id, k -> new java.util.ArrayList<>()).add(p);
                    });
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list documents in " + dir, e);
        }
        return byId;
    }
}
