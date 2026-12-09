package com.asmln.susek.service;

import com.asmln.rest.model.File;
import com.asmln.rest.model.FileUpdate;
import com.asmln.rest.model.ProjectStatus;
import com.asmln.susek.model.FileDownload;
import com.asmln.susek.model.FileUpload;
import com.asmln.susek.model.exception.ProjectGoneException;
import com.asmln.susek.model.exception.ProjectNotFoundException;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class FileService {

    private final ProjectService projectService;

    public FileService(ProjectService projectService) {
        this.projectService = projectService;
    }

    public File uploadFile(FileUpload fileUpload) {
        var projectUid = fileUpload.projectUid();
        var project = projectService.getByUid(projectUid);
        if (project == null) {
            throw new ProjectNotFoundException(projectUid);
        }
        if (!ProjectStatus.ACTIVE.equals(project.status())) {
            throw new ProjectGoneException(projectUid);
        }
        //TODO
        return null;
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

    public File obtainFile(UUID projectFileUid) {
        return null;
    }

    public File updateFile(FileUpdate fileUpdate) {
        //TODO
        return null;
    }

    public void deleteFile(UUID projectFileUid) {
        //TODO
    }
}
