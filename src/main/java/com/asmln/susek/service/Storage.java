package com.asmln.susek.service;

import com.asmln.rest.model.StorageFile;
import com.asmln.susek.model.exception.StorageException;
import org.jspecify.annotations.NonNull;

import java.io.InputStream;
import java.time.Instant;

public interface Storage {

    /**
     * Запись потока во временный файл.
     * @param storageFileName   имя файла для хранилища
     * @param originalFileName  присланное имя файла
     * @param inputStream       поток данных
     * @return                  StorageFile с информацией о файле
     * @throws StorageException исключение при записи
     */
    StorageFile writeTmpFile(@NonNull String storageFileName, @NonNull String originalFileName, @NonNull InputStream inputStream) throws StorageException;

    /**
     * Удаление временного файла.
     * @param storageFileName   имя файла
     */
    void deleteTmpFile(@NonNull String storageFileName);

    /**
     * Размещение файла на постоянное место жительства.
     *
     * @param storageFileName   имя файла
     * @param instant           время создания файла
     */
    void settleFile(@NonNull String storageFileName, @NonNull Instant instant);
}
