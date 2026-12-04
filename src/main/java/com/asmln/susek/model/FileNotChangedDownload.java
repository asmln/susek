package com.asmln.susek.model;

import tools.jackson.databind.JsonNode;

import java.util.UUID;

public record FileNotChangedDownload(
        UUID projectFileUid,
        String checksum,
        String cacheControl,
        JsonNode metadata
) implements FileDownload {
}
