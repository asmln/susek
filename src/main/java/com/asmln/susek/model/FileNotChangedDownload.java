package com.asmln.susek.model;

import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

public record FileNotChangedDownload(
        UUID projectFileUid,
        String checksum,
        Instant updatedAt,
        String cacheControl,
        JsonNode metadata
) implements FileDownload {
}
