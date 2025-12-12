package com.example;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

public class ForbiddenWordsController {

    @FXML
    private TextArea forbiddenWordsArea;
    @FXML
    private TextField sourceFolderField;
    @FXML
    private TextField destinationFolderField;
    @FXML
    private Button startBtn, pauseBtn, resumeBtn, stopBtn;
    @FXML
    private Label statusLabel;
    @FXML
    private ProgressBar overallProgress, currentFileProgress;
    @FXML
    private Label filesProcessedLabel, filesFoundLabel, totalReplacementsLabel;
    @FXML
    private TextArea resultsArea;

    private File sourceInput;
    private File destinationDir;
    private ProcessingTask processingTask;

    @FXML
    public void onLoadWords() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Forbidden Words File");
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text Files", "*.txt"));
        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            try {
                String content = Files.readString(file.toPath());
                forbiddenWordsArea.setText(content);
            } catch (IOException e) {
                showError("Error loading file", e.getMessage());
            }
        }
    }

    @FXML
    public void onSelectSourceFile() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("Select Single Source File");
        File file = fileChooser.showOpenDialog(null);
        if (file != null) {
            sourceInput = file;
            sourceFolderField.setText(file.getAbsolutePath());
        }
    }

    @FXML
    public void onSelectSourceFolder() {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Select Source Folder");
        File file = dc.showDialog(null);
        if (file != null) {
            sourceInput = file;
            sourceFolderField.setText(file.getAbsolutePath());
        }
    }

    @FXML
    public void onSelectDestination() {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Select Destination Folder");
        File file = dc.showDialog(null);
        if (file != null) {
            destinationDir = file;
            destinationFolderField.setText(file.getAbsolutePath());
        }
    }

    @FXML
    public void onStart() {

        if (sourceInput == null && !sourceFolderField.getText().isBlank()) {
            File manualFile = new File(sourceFolderField.getText());
            if (manualFile.exists()) {
                sourceInput = manualFile;
            }
        }

        else if (sourceInput != null && !sourceFolderField.getText().isBlank()
                && !sourceInput.getAbsolutePath().equals(sourceFolderField.getText())) {
            File manualFile = new File(sourceFolderField.getText());
            if (manualFile.exists()) {
                sourceInput = manualFile;
            }
        }

        if (destinationDir == null && !destinationFolderField.getText().isBlank()) {
            File manualDir = new File(destinationFolderField.getText());
            if (manualDir.exists()) {
                destinationDir = manualDir;
            }
        } else if (destinationDir != null && !destinationFolderField.getText().isBlank()
                && !destinationDir.getAbsolutePath().equals(destinationFolderField.getText())) {
            File manualDir = new File(destinationFolderField.getText());
            if (manualDir.exists()) {
                destinationDir = manualDir;
            }
        }

        if (sourceInput == null || !sourceInput.exists()) {
            showError("Missing Input",
                    "Please select a valid source file or folder.\n(Use buttons or type a valid path)");
            return;
        }
        if (destinationDir == null || !destinationDir.exists()) {
            showError("Missing Input", "Please select a valid destination folder.\n(Use buttons or type a valid path)");
            return;
        }

        String wordsText = forbiddenWordsArea.getText();
        if (wordsText == null || wordsText.isBlank()) {
            showError("Missing Input", "Please enter forbidden words.");
            return;
        }

        Set<String> forbiddenWords = Arrays.stream(wordsText.split("\\R"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet());

        resultsArea.clear();
        filesProcessedLabel.setText("0");
        filesFoundLabel.setText("0");
        totalReplacementsLabel.setText("0");
        overallProgress.setProgress(0);
        currentFileProgress.setProgress(0);

        startBtn.setDisable(true);
        pauseBtn.setDisable(false);
        resumeBtn.setDisable(true);
        stopBtn.setDisable(false);

        processingTask = new ProcessingTask(sourceInput, destinationDir, forbiddenWords);
        Thread thread = new Thread(processingTask);
        thread.setDaemon(true);
        thread.start();
    }

    @FXML
    public void onPause() {
        if (processingTask != null) {
            processingTask.pause();
            pauseBtn.setDisable(true);
            resumeBtn.setDisable(false);
            statusLabel.setText("Paused");
        }
    }

    @FXML
    public void onResume() {
        if (processingTask != null) {
            processingTask.resume();
            pauseBtn.setDisable(false);
            resumeBtn.setDisable(true);
            statusLabel.setText("Processing...");
        }
    }

    @FXML
    public void onStop() {
        if (processingTask != null) {
            processingTask.stopProcessing();
            statusLabel.setText("Stopping...");
        }
    }

    private void showError(String header, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.showAndWait();
    }

    class ProcessingTask extends Task<Void> {
        private final File inputSource;
        private final File dest;
        private final Set<String> words;

        private final PauseControl pauseControl = new PauseControl();
        private volatile boolean cancelled = false;

        private final Semaphore semaphore = new Semaphore(4);
        private final Object activeThreadsLock = new Object();
        private final AtomicInteger activeThreadsCount = new AtomicInteger(0);

        private final AtomicInteger processedCount = new AtomicInteger(0);
        private final AtomicInteger foundCount = new AtomicInteger(0);
        private final AtomicLong replacementCount = new AtomicLong(0);
        private final ConcurrentHashMap<String, Integer> wordFrequency = new ConcurrentHashMap<>();
        private final List<String> processedFileReport = Collections.synchronizedList(new ArrayList<>());

        public ProcessingTask(File inputSource, File dest, Set<String> words) {
            this.inputSource = inputSource;
            this.dest = dest;
            this.words = words;
        }

        public void pause() {
            pauseControl.pause();
        }

        public void resume() {
            pauseControl.resume();
        }

        public void stopProcessing() {
            cancelled = true;
            resume();
        }

        @Override
        protected Void call() throws Exception {
            updateMessage("Scanning files...");

            List<Path> filesToProcess = new ArrayList<>();
            if (inputSource.isDirectory()) {
                try (var stream = Files.walk(inputSource.toPath())) {
                    filesToProcess = stream.filter(Files::isRegularFile).collect(Collectors.toList());
                }
            } else {
                filesToProcess.add(inputSource.toPath());
            }

            int totalFiles = filesToProcess.size();

            for (int i = 0; i < totalFiles; i++) {
                if (cancelled)
                    break;

                pauseControl.check();

                semaphore.acquire();

                activeThreadsCount.incrementAndGet();

                Path file = filesToProcess.get(i);
                final double prog = (double) (i + 1) / totalFiles;

                Thread t = new Thread(() -> {
                    try {
                        processSingleFile(file);
                    } finally {

                        semaphore.release();
                        if (activeThreadsCount.decrementAndGet() == 0) {
                            synchronized (activeThreadsLock) {
                                activeThreadsLock.notifyAll();
                            }
                        }

                        synchronized (activeThreadsLock) {
                            activeThreadsLock.notifyAll();
                        }
                    }
                });
                t.setDaemon(true);
                t.start();

                Platform.runLater(() -> {
                    overallProgress.setProgress(prog);
                    filesProcessedLabel.setText(String.valueOf(processedCount.get()));
                });
            }
            synchronized (activeThreadsLock) {
                while (activeThreadsCount.get() > 0) {
                    activeThreadsLock.wait();
                }
            }

            if (!cancelled) {
                generateReport();
            }

            Platform.runLater(() -> {
                statusLabel.setText(cancelled ? "Stopped" : "Completed");
                startBtn.setDisable(false);
                pauseBtn.setDisable(true);
                resumeBtn.setDisable(true);
                stopBtn.setDisable(true);
            });
            return null;
        }

        private void processSingleFile(Path filePath) {
            try {
                Platform.runLater(() -> statusLabel.setText("Processing: " + filePath.getFileName()));

                String content;
                try {
                    content = Files.readString(filePath, StandardCharsets.UTF_8);
                } catch (Exception e) {
                    return;
                }

                String originalContent = content;
                boolean found = false;
                int localReplacements = 0;

                for (String word : words) {
                    if (content.contains(word)) {
                        found = true;
                        int count = (content.length() - content.replace(word, "").length()) / word.length();
                        wordFrequency.merge(word, count, Integer::sum);
                        localReplacements += count;
                        content = content.replace(word, "*******");
                    }
                }

                processedCount.incrementAndGet();

                if (found) {
                    foundCount.incrementAndGet();
                    replacementCount.addAndGet(localReplacements);

                    Path destOriginal = dest.toPath().resolve(filePath.getFileName());
                    Files.writeString(destOriginal, originalContent);

                    String name = filePath.getFileName().toString();
                    String nameNoExt = name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
                    String ext = name.contains(".") ? name.substring(name.lastIndexOf('.')) : "";
                    Path destRedacted = dest.toPath().resolve(nameNoExt + "_filtered" + ext);
                    Files.writeString(destRedacted, content);

                    String reportLine = String.format("File: %s | Size: %d bytes | Replacements: %d",
                            filePath.getFileName(), Files.size(filePath), localReplacements);
                    processedFileReport.add(reportLine);

                    Platform.runLater(() -> {
                        filesFoundLabel.setText(String.valueOf(foundCount.get()));
                        totalReplacementsLabel.setText(String.valueOf(replacementCount.get()));
                    });
                }
            } catch (IOException e) {
                System.err.println("Error processing " + filePath);
            }
        }

        private void generateReport() {
            StringBuilder report = new StringBuilder();
            report.append("=== Forbidden Words Search Report ===\n");
            report.append("Date: ").append(new Date()).append("\n\n");

            report.append("--- Top 10 Forbidden Words ---\n");
            wordFrequency.entrySet().stream()
                    .sorted((e1, e2) -> e2.getValue().compareTo(e1.getValue()))
                    .limit(10)
                    .forEach(e -> report.append(e.getKey()).append(": ").append(e.getValue()).append("\n"));

            report.append("\n--- Processed Files ---\n");
            processedFileReport.forEach(line -> report.append(line).append("\n"));

            try {
                Files.writeString(dest.toPath().resolve("report.txt"), report.toString());
                Platform.runLater(() -> resultsArea.setText(report.toString()));
            } catch (IOException e) {
                Platform.runLater(() -> resultsArea.setText("Error saving report: " + e.getMessage()));
            }
        }
    }

    class PauseControl {
        private boolean paused = false;

        public synchronized void check() {
            while (paused) {
                try {
                    wait();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        public synchronized void pause() {
            paused = true;
        }

        public synchronized void resume() {
            paused = false;
            notifyAll();
        }
    }
}