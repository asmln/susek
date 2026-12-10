package com.asmln.susek.repository;

import com.asmln.rest.model.Project;
import com.asmln.rest.model.ProjectStatus;
import com.asmln.rest.model.StorageFile;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;

@Repository
public class StorageFileRepository {

    private final JdbcClient jdbcClient;

    public StorageFileRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public StorageFile saveFile(StorageFile storageFile) {
        return jdbcClient.sql("""
                WITH inserted AS (
                    INSERT INTO storage_file (
                        uid,
                        size,
                        checksum,
                        checksum_alg,
                        content_type,
                        file_name
                    )
                    VALUES (
                        :uid,
                        :size,
                        :checksum,
                        :checksum_alg,
                        :content_type,
                        :file_name
                    )
                    ON CONFLICT (checksum_alg, checksum) DO NOTHING
                    RETURNING uid, size, checksum, checksum_alg, content_type, file_name, created_at, updated_at
                )
                SELECT uid, size, checksum, checksum_alg, content_type, file_name, created_at, updated_at
                    FROM inserted
                    UNION ALL
                SELECT uid, size, checksum, checksum_alg, content_type, file_name, created_at, updated_at
                    FROM storage_file
                    WHERE checksum_alg = :checksum_alg
                    AND checksum = :checksum
                    AND NOT EXISTS (SELECT 1 FROM inserted);
                """)
                .param("uid", storageFile.storageFileUid())
                .param("size", storageFile.size())
                .param("checksum", storageFile.checksum())
                .param("checksum_alg", storageFile.checksumAlg())
                .param("content_type", storageFile.contentType())
                .param("file_name", storageFile.storageFileName())
                .query(this::mapStorageFile)
                .single();
    }

    private StorageFile mapStorageFile(ResultSet rs, int rowNum) throws SQLException {
        return new StorageFile(
                rs.getObject("uid", UUID.class),
                rs.getLong("size"),
                rs.getString("checksum"),
                rs.getString("checksum_alg"),
                rs.getString("content_type"),
                rs.getString("file_name"),
                JdbcUtil.getInstant(rs,"created_at"),
                JdbcUtil.getInstant(rs,"updated_at")
        );
    }
}
