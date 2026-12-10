package com.asmln.susek.service;

import com.asmln.rest.model.StorageFile;
import com.asmln.susek.model.exception.StorageException;
import com.asmln.susek.model.exception.StorageIOException;
import org.apache.tika.Tika;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class FileSystemStorage implements Storage {

    private final static String HASH_ALGORITHM = "SHA-256";
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy/MM").withZone(ZoneOffset.UTC);
    private final Path tempDir;
    private final Path storageDir;
    private final Tika tika = new Tika();

    public FileSystemStorage(@Value("${storage.temp.path}") String tempPath, @Value("${storage.filesystem.path}") String storagePath) {
        this.tempDir = Path.of(tempPath).toAbsolutePath();
        this.storageDir = Path.of(storagePath).toAbsolutePath();
    }

    @Override
    public StorageFile writeTmpFile(@NonNull String storageFileName, @NonNull String originalFileName, @NonNull InputStream inputStream) throws StorageException {
        Path tempFile = tempDir.resolve(storageFileName);
        try {
            MessageDigest digest = MessageDigest.getInstance(HASH_ALGORITHM);
            try (
                    BufferedInputStream bufferedIS = new BufferedInputStream(inputStream);
                    DigestInputStream digestIS = new DigestInputStream(bufferedIS, digest);
                    OutputStream out = Files.newOutputStream(
                            tempFile,
                            StandardOpenOption.CREATE_NEW,
                            StandardOpenOption.WRITE
                    )
            ) {
                String detectedMimeType = tika.detect(bufferedIS, originalFileName);
                long bytesCopied = digestIS.transferTo(out);
                String hashHex = HexFormat.of().formatHex(digest.digest());
                return new StorageFile(null, bytesCopied, hashHex, HASH_ALGORITHM, detectedMimeType, storageFileName, null, null);
            }
        } catch (IOException e) {
            throw new StorageIOException("Исключение при сохранении временного файла", e);
        } catch (NoSuchAlgorithmException e) {
            throw new StorageException("Не найден алгоритм " + HASH_ALGORITHM, e);
        }
    }

    @Override
    public void deleteTmpFile(@NonNull String storageFileName) {
        try {
            Files.deleteIfExists(tempDir.resolve(storageFileName));
        } catch (IOException e) {
            throw new StorageIOException("Исключение при удалении временного файла", e);
        }
    }

    @Override
    public void settleFile(@NonNull String storageFileName, @NonNull Instant instant) {
        String yearMonth = YEAR_MONTH_FORMATTER.format(instant); // сразу вернёт "2026/12"
        String prefix = storageFileName.substring(0, 2).toLowerCase();
        var target = storageDir
                .resolve(yearMonth)
                .resolve(prefix)
                .resolve(storageFileName)
                .normalize();
        var source = tempDir.resolve(storageFileName);
        try {
            try {
                // Мгновенный перенос на уровне метаданных ФС (работает, если один диск/том)
                Files.move(source, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                // Fallback: если папки на разных дисках/томах, копируем и удаляем исходник
                Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new StorageIOException("Исключение при размещении файла " + storageFileName, e);
        }
    }
}
