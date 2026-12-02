package com.asmln.susek.repository;

import com.asmln.rest.model.Project;
import com.asmln.rest.model.ProjectCreate;
import com.asmln.rest.model.ProjectStatus;
import com.asmln.rest.model.ProjectUpdate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class ProjectRepository {
    private static final String SELECT_PROJECT = """
        SELECT uid,
               name,
               created_at,
               updated_at,
               inactive_at,
               deleted_at
        FROM project
        """;

    private final JdbcClient jdbcClient;

    public ProjectRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public Project save(ProjectCreate project) {
        return jdbcClient.sql("""
                INSERT INTO project (
                    uid,
                    name
                )
                VALUES (
                    :uid,
                    :name
                )
                RETURNING
                    uid,
                    name,
                    created_at,
                    updated_at,
                    inactive_at,
                    deleted_at
                """)
                .param("uid", project.uid())
                .param("name", project.name())
                .query(this::mapProject)
                .single();
    }

    public List<Project> findActive(int limit, int offset) {
        return jdbcClient.sql(SELECT_PROJECT + """
                WHERE deleted_at IS NULL
                AND inactive_at IS NULL
                ORDER BY created_at DESC, uid
                LIMIT :limit OFFSET :offset
                """)
                .param("limit", limit)
                .param("offset", offset)
                .query(this::mapProject)
                .list();
    }

    public int countActive() {
        return jdbcClient.sql("""
                SELECT count(*)
                FROM project
                WHERE deleted_at IS NULL
                AND inactive_at IS NULL
                """)
                .query(Integer.class)
                .single();
    }

    public Optional<Project> findByUid(String uid) {
        return jdbcClient.sql(SELECT_PROJECT + """
                WHERE uid = :uid
                """)
                .param("uid", uid)
                .query(this::mapProject)
                .optional();
    }

    public boolean existsByUid(String uid) {
        return jdbcClient.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM project
                    WHERE uid = :uid
                )
                """)
                .param("uid", uid)
                .query(Boolean.class)
                .single();
    }

    public boolean existsActiveByUid(String uid) {
        return jdbcClient.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM project
                    WHERE uid = :uid
                      AND deleted_at IS NULL
                      AND inactive_at IS NULL
                )
                """)
                .param("uid", uid)
                .query(Boolean.class)
                .single();
    }

    public boolean existsActiveByName(String name) {
        return jdbcClient.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM project
                    WHERE lower(name) = lower(:name)
                      AND deleted_at IS NULL
                      AND inactive_at IS NULL
                )
                """)
                .param("name", name)
                .query(Boolean.class)
                .single();
    }

    public Optional<Project> update(String projectUid, ProjectUpdate project) {
        return jdbcClient.sql("""
                        UPDATE project
                            SET name = :name,
                                inactive_at = CASE
                                    WHEN :status = 'INACTIVE' AND inactive_at IS NULL THEN now()
                                    WHEN :status = 'ACTIVE' THEN NULL
                                    ELSE inactive_at
                                END,
                                deleted_at = CASE
                                    WHEN :status = 'DELETED' AND deleted_at IS NULL THEN now()
                                    ELSE deleted_at
                                END,
                                updated_at = now()
                            WHERE uid = :uid
                              AND deleted_at IS NULL
                            RETURNING
                                uid,
                                name,
                                created_at,
                                updated_at,
                                inactive_at,
                                deleted_at
                """)
                .param("uid", projectUid)
                .param("name", project.name())
                .param("status", project.status().name())
                .query(this::mapProject)
                .optional();
    }

    public int markDeleted(String uid) {
        return jdbcClient.sql("""
                UPDATE project
                SET deleted_at = now(),
                    updated_at = now()
                WHERE uid = :uid
                  AND deleted_at IS NULL
                """)
                .param("uid", uid)
                .update();
    }

    private Project mapProject(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        var deletedAt = getInstant(rs, "deleted_at");
        var inactiveAt = getInstant(rs, "inactive_at");
        return new Project(
                rs.getString("uid"),
                rs.getString("name"),
                deletedAt != null ? ProjectStatus.DELETED : (inactiveAt != null ? ProjectStatus.INACTIVE : ProjectStatus.ACTIVE),
                getInstant(rs,"created_at"),
                getInstant(rs, "updated_at"),
                inactiveAt,
                deletedAt
        );
    }

    private Instant getInstant(ResultSet rs, String columnName) throws SQLException {
        OffsetDateTime odt = rs.getObject(columnName, OffsetDateTime.class);
        return odt != null ? odt.toInstant() : null;
    }
}
