package com.example.addon.utils;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

public class FileUtils {
    private static final String BASE_PATH = "minescript/";

    public static void writeToFile(String filename, String status) {
        try {
            Files.createDirectories(Paths.get(BASE_PATH));
            try (FileWriter fw = new FileWriter(BASE_PATH + filename)) {
                fw.write(status);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static List<String> readLines(String filename) {
        try {
            return Files.readAllLines(Paths.get(BASE_PATH + filename));
        } catch (IOException e) {
            return new ArrayList<>();
        }
    }
    public static void createFileIfNotExists(String filename) {
        Path path = Paths.get(BASE_PATH + filename);
        try {
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, "");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
