package com.asmln.susek.repository;

import com.asmln.rest.model.ProjectCreate;
import com.asmln.susek.TestcontainersConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jdbc.test.autoconfigure.JdbcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@JdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({TestcontainersConfig.class, ProjectRepository.class})
class ProjectRepositoryTest {
    @Autowired
    private ProjectRepository projectRepository;

    @Test
    void saveProject_okForNewProject() {
        var projectCreate = new ProjectCreate(
                "test",
                "new project"
        );
        var beforeSave = Instant.now();
        var savedProject = projectRepository.save(projectCreate);
        var afterSave = Instant.now();
        var reloadedProject = projectRepository.findByUid(projectCreate.uid())
                .orElseThrow(() -> new AssertionError("Project should be found after save"));
        assertThat(savedProject).isNotNull();
        assertThat(reloadedProject).isNotNull();
        assertThat(savedProject.uid()).isEqualTo(projectCreate.uid());
        assertThat(savedProject.name()).isEqualTo(projectCreate.name());
        assertThat(reloadedProject)
                .usingRecursiveComparison()
                .isEqualTo(savedProject);
        assertThat(reloadedProject.createdAt()).isBetween(beforeSave, afterSave);
        assertThat(reloadedProject.inactiveAt()).isNull();
        assertThat(reloadedProject.deletedAt()).isNull();
    }

    @Test
    void saveProject_exceptionForDuplicateProjectUid() {
        var project1 = new ProjectCreate(
                "test",
                "new project"
        );
        var project2 = new ProjectCreate(
                "test",
                "duplicate project"
        );
        projectRepository.save(project1);
        assertThatThrownBy(() -> projectRepository.save(project2))
                .isInstanceOf(DuplicateKeyException.class)
                .hasMessageContaining("test");
    }
}
