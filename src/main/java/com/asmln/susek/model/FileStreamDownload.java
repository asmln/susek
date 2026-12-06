package com.asmln.susek.model;

import com.asmln.rest.model.ContentDisposition;
import tools.jackson.databind.JsonNode;

import java.io.InputStream;
import java.time.Instant;
import java.util.UUID;

public record FileStreamDownload(
        InputStream content,
        Long size,
        UUID projectFileUid,
        String checksum,
        Instant updatedAt,
        String contentType,
        ContentDisposition contentDisposition,
        String cacheControl,
        JsonNode metadata
) implements FileDownload {
}
