package com.asmln.susek.service;

import com.asmln.rest.model.*;
import com.asmln.susek.model.exception.ProjectNotFoundException;
import com.asmln.susek.model.exception.ProjectUidAlreadyTakenException;
import com.asmln.susek.repository.ProjectRepository;
import org.springframework.dao.DuplicateKeyException;

public class ProjectService {

    private final ProjectRepository projectRepository;

    public ProjectService(ProjectRepository projectRepository) {
        this.projectRepository = projectRepository;
    }

    public ProjectList list(ProjectStatus projectStatus, int limit, int offset) {
        var pList = projectRepository.findActive(limit, offset);
        var total = projectRepository.countActive();
        return new ProjectList(pList, total, limit, offset);
    }

    public Project create(ProjectCreate createRequest) {
        try {
            return projectRepository.save(createRequest);
        } catch (DuplicateKeyException ex) {
            throw new ProjectUidAlreadyTakenException(createRequest.uid());
        }
    }

    public Project getByUid(String projectUid) {
        return projectRepository.findByUid(projectUid)
                .orElseThrow(() -> new ProjectNotFoundException(projectUid));
    }

    public Project update(String projectUid, ProjectUpdate updateRequest) {
        return projectRepository.update(projectUid, updateRequest)
                .orElseThrow(() -> new ProjectNotFoundException(projectUid));
    }

    public void delete(String projectUid) {
        projectRepository.markDeleted(projectUid);
    }
}
