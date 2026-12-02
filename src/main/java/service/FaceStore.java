package service;

import model.GrayImage;
import model.Student;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/** Saves/loads enrolled face images as PNGs: faces/&lt;studentId&gt;/000.png, 001.png, ... */
public class FaceStore {

    private final Path root;

    public FaceStore(Path root) {
        this.root = root;
    }

    private Path dirFor(String studentId) {
        if (!Student.isValidStudentId(studentId)) {
            throw new IllegalArgumentException("Invalid student id: " + studentId);
        }
        return root.resolve(studentId);
    }

    public void save(String studentId, int index, GrayImage image) throws IOException {
        Path dir = dirFor(studentId);
        Files.createDirectories(dir);
        Path file = dir.resolve(String.format("%03d.png", index));
        if (!ImageIO.write(image.toBufferedImage(), "png", file.toFile())) {
            throw new IOException("No PNG writer available");
        }
    }

    public List<GrayImage> load(String studentId) throws IOException {
        List<GrayImage> images = new ArrayList<>();
        Path dir = dirFor(studentId);
        if (!Files.isDirectory(dir)) {
            return images;
        }
        List<Path> files = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
            stream.forEach(files::add);
        }
        files.sort(Comparator.naturalOrder());
        for (Path file : files) {
            BufferedImage img = ImageIO.read(file.toFile());
            if (img != null) {
                images.add(GrayImage.fromBufferedImage(img));
            }
        }
        return images;
    }

    public int count(String studentId) {
        Path dir = dirFor(studentId);
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (Stream<Path> s = Files.list(dir)) {
            return (int) s.filter(p -> p.toString().endsWith(".png")).count();
        } catch (IOException e) {
            return 0;
        }
    }

    /** Removes all stored samples (and the folder) of one student. */
    public void delete(String studentId) throws IOException {
        Path dir = dirFor(studentId);
        if (!Files.isDirectory(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            List<Path> paths = walk.sorted(Comparator.reverseOrder()).toList();
            for (Path p : paths) {
                Files.deleteIfExists(p);
            }
        }
    }
}
