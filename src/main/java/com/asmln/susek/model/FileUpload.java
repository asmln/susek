package com.asmln.susek.model;

import com.asmln.rest.model.ContentDisposition;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.InputStream;
import java.util.UUID;

public record FileUpload(
        InputStream content,
        long size,
        String originalFilename,
        String detectedContentType,
        String projectUid,
        String businessUrl,
        String filename,
        String contentTypeOverride,
        ContentDisposition contentDisposition,
        String cacheControl,
        JsonNode metadata
) {
    public static FileUpload from(
            MultipartFile file,
            InputStream openedStream,
            String projectUid,
            String businessUrl,
            String filename,
            String contentType,
            ContentDisposition contentDisposition,
            String cacheControl,
            JsonNode metadata
    ) {
        String effectiveFilename = (filename != null && !filename.isBlank())
                ? filename
                : UUID.randomUUID().toString();

        return new FileUpload(
                openedStream,
                file.getSize(),
                file.getOriginalFilename(),
                file.getContentType(),
                projectUid,
                businessUrl,
                effectiveFilename,
                contentType,
                contentDisposition,
                cacheControl,
                metadata
        );
    }
}
