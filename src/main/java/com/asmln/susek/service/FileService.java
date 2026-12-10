package com.asmln.susek.service;

import com.asmln.rest.model.FileUpdate;
import com.asmln.rest.model.ProjectFile;
import com.asmln.rest.model.ProjectStatus;
import com.asmln.susek.model.FileDownload;
import com.asmln.susek.model.FileUpload;
import com.asmln.susek.model.exception.ProjectGoneException;
import com.asmln.susek.model.exception.ProjectNotFoundException;
import com.asmln.susek.repository.ProjectFileRepository;
import com.asmln.susek.repository.StorageFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

@Service
public class FileService {

    private final ProjectService projectService;
    private final StorageFileRepository storageFileRepository;
    private final ProjectFileRepository projectFileRepository;
    private final Storage storage;
    private final TransactionTemplate transactionTemplate;

    public FileService(ProjectService projectService, StorageFileRepository storageFileRepository, ProjectFileRepository projectFileRepository, Storage storage, TransactionTemplate transactionTemplate) {
        this.projectService = projectService;
        this.storageFileRepository = storageFileRepository;
        this.projectFileRepository = projectFileRepository;
        this.storage = storage;
        this.transactionTemplate = transactionTemplate;
    }

    public ProjectFile uploadFile(FileUpload fileUpload) {
        var projectUid = fileUpload.projectUid();
        var project = projectService.getByUid(projectUid);
        if (project == null) {
            throw new ProjectNotFoundException(projectUid);
        }
        if (!ProjectStatus.ACTIVE.equals(project.status())) {
            throw new ProjectGoneException(projectUid);
        }
        var storageFileName = UUID.randomUUID().toString().replace("-", "");
        var storageFile = storage.writeTmpFile(storageFileName, fileUpload.originalFilename(), fileUpload.content());
        // Может быть ситуация, когда два одинаковых файла одновременно грузятся.
        // Запись во временный файл выполнилась выше. Она может быть медленной при медленном соединении + нам нужен хэш до начала транзакции.
        // Перенести файл на постоянное место жительства должен только один поток.
        // Для этого используются вставка в БД и перемещение (если файл новый) в одной транзакции.
        // Файлы планируются небольшие (до 20 MB) и при переносе стараемся использовать быструю операцию.
        try {
            return transactionTemplate.execute(_ -> {
                var savedStorageFile = storageFileRepository.saveFile(storageFile);
                if (storageFileName.equals(savedStorageFile.storageFileName())) {
                    // Новый файл. Тут надо его перенести на постоянное место жительства:
                    storage.settleFile(storageFileName, savedStorageFile.createdAt());
                }
                // В любом случае создаём ProjectFile, даже если на основе старого StorageFile:
                return projectFileRepository.saveFile(fileUpload, savedStorageFile);
            });
        } finally {
            // Не получилось поместить файл в хранилище
            storage.deleteTmpFile(storageFileName);
        }
    }

    public FileDownload downloadFile(UUID projectFileUid, String checksum) {
        //TODO
        return null;
    }

    public FileDownload downloadFile(String projectUid, String businessUrl, String checksum) {
        //TODO
        return null;
    }

    public FileDownload obtainFileMetadata(UUID projectFileUid, String checksum) {
        //TODO
        return null;
    }

    public FileDownload obtainFileMetadata(String projectUid, String businessUrl, String checksum) {
        //TODO
        return null;
    }

    public ProjectFile obtainFile(UUID projectFileUid) {
        return null;
    }

    public ProjectFile updateFile(FileUpdate fileUpdate) {
        //TODO
        return null;
    }

    public void deleteFile(UUID projectFileUid) {
        //TODO
    }
}
