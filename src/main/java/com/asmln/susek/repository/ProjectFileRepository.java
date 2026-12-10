package com.asmln.susek.repository;

import com.asmln.rest.model.*;
import com.asmln.susek.model.FileUpload;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

@Repository
public class ProjectFileRepository {

    private final JdbcClient jdbcClient;
    private final JsonMapper jsonMapper;

    public ProjectFileRepository(JdbcClient jdbcClient, JsonMapper jsonMapper) {
        this.jdbcClient = jdbcClient;
        this.jsonMapper = jsonMapper;
    }

    public ProjectFile saveFile(FileUpload fileUpload, StorageFile storageFile) {
        var metadata = fileUpload.metadata();
        return jdbcClient.sql("""
                INSERT INTO project_file (
                    project_uid,
                    storage_file_uid,
                    business_url,
                    file_name,
                    cache_control,
                    content_disposition,
                    content_type,
                    metadata,
                    revision
                )
                VALUES (
                    :project_uid,
                    :storage_file_uid,
                    :business_url,
                    :file_name,
                    :cache_control,
                    :content_disposition,
                    :content_type,
                    CAST(:metadata AS jsonb),
                    0
                )
                RETURNING uid, project_uid, storage_file_uid, business_url, file_name, cache_control,
                    content_disposition, content_type, metadata, revision, created_at, updated_at, inactive_at, deleted_at;
                """)
                .param("project_uid", fileUpload.projectUid())
                .param("storage_file_uid", storageFile.storageFileUid())
                .param("business_url", fileUpload.businessUrl())
                .param("file_name", fileUpload.filename())
                .param("cache_control", fileUpload.cacheControl())
                .param("content_disposition", fileUpload.contentDisposition())
                .param("content_type", fileUpload.contentTypeOverride())
                .param("metadata", metadata != null ? jsonMapper.writeValueAsString(metadata) : null)
                .query((rs, rowNum) -> mapFile(rs, rowNum, storageFile))
                .single();
    }

    private ProjectFile mapFile(ResultSet rs, int rowNum, StorageFile storageFile) throws SQLException {
        var metadataJsonStr = rs.getString("metadata");
        JsonNode metadata = metadataJsonStr != null ? jsonMapper.readTree(metadataJsonStr) : null;
        var deletedAt = JdbcUtil.getInstant(rs, "deleted_at");
        var inactiveAt = JdbcUtil.getInstant(rs, "inactive_at");
        return new ProjectFile(
                rs.getObject("uid", UUID.class),
                rs.getString("project_uid"),
                rs.getString("business_url"),
                rs.getString("file_name"),
                rs.getString("cache_control"),
                ContentDisposition.fromValue(rs.getString("content_disposition")),
                rs.getString("content_type"),
                metadata,
                deletedAt != null ? FileStatus.DELETED : (inactiveAt != null ? FileStatus.INACTIVE : FileStatus.ACTIVE),
                rs.getInt("revision"),
                JdbcUtil.getInstant(rs,"created_at"),
                JdbcUtil.getInstant(rs,"updated_at"),
                inactiveAt,
                deletedAt,
                storageFile
        );
    }
}
