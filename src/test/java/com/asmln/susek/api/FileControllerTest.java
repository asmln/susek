package com.asmln.susek.api;

import com.asmln.rest.model.ContentDisposition;
import com.asmln.rest.model.File;
import com.asmln.rest.model.FileStatus;
import com.asmln.rest.model.StorageFile;
import com.asmln.susek.model.FileStreamDownload;
import com.asmln.susek.service.FileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(FileController.class)
public class FileControllerTest {
    private static final String PROJECT_UID_ADS = "ads";
    private static final String PROJECT_UID_TEST = "test";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FileService fileService;

    @Test
    void uploadFile_returns200() throws Exception {
        var projectFileUid = UUID.randomUUID();
        var storageFileUid = UUID.randomUUID();
        var fileBytes = "avatar-binary-content".getBytes(StandardCharsets.UTF_8);
        var checksum = sha256Hex(fileBytes);
        var checksumAlg = "SHA256";
        var fileName = "avatar.jpg";
        var contentType = MediaType.IMAGE_JPEG_VALUE;
        var contentDisposition = ContentDisposition.INLINE;
        var filePart = new MockMultipartFile(
                "file", fileName, contentType, fileBytes
        );
        var businessUrl = "getUserImage?a=1";
        var metadata = "{\"uploadedBy\":\"user-77\"}";

        when(fileService.uploadFile(any()))
                .thenReturn(
                        new File(
                                projectFileUid,
                                PROJECT_UID_ADS,
                                businessUrl,
                                fileName,
                                contentType,
                                contentDisposition,
                                null,
                                objectMapper.readTree(metadata),
                                FileStatus.ACTIVE,
                                0,
                                Instant.now(),
                                Instant.now(),
                                null,
                                null,
                                new StorageFile(
                                        storageFileUid,
                                        filePart.getSize(),
                                        checksum,
                                        checksumAlg,
                                        contentType,
                                        Instant.now()
                                )
                        )
                );

        mockMvc.perform(multipart("/files")
                        .file(filePart)
                        .param("projectUid", PROJECT_UID_ADS)
                        .param("businessUrl", businessUrl)
                        .param("filename", fileName)
                        .param("contentDisposition", contentDisposition.getValue())
                        .param("contentType", contentType)
                        .param("cacheControl", "")
                        .param("metadata", metadata))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.LOCATION, "/files/" + projectFileUid))
                .andExpect(jsonPath("$.projectFileUid").value(projectFileUid.toString()))
                .andExpect(jsonPath("$.projectUid").value(PROJECT_UID_ADS))
                .andExpect(jsonPath("$.status").value(FileStatus.ACTIVE.getValue()))
                .andExpect(jsonPath("$.businessUrl").value(businessUrl))
                .andExpect(jsonPath("$.storage.checksumAlg").value(checksumAlg))
                .andExpect(jsonPath("$.storage.checksum").value(checksum))
                .andReturn();
    }

    @Test
    void downloadFile_returns200() throws Exception {
        var projectFileUid = UUID.randomUUID();
        var fileBytes = "avatar-binary-content".getBytes(StandardCharsets.UTF_8);
        var checksum = sha256Hex(fileBytes);
        var contentType = MediaType.IMAGE_JPEG_VALUE;
        var contentDisposition = ContentDisposition.INLINE;
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");

        when(fileService.downloadFile(projectFileUid, null))
                .thenReturn(
                        new FileStreamDownload(
                                new ByteArrayInputStream(fileBytes),
                                projectFileUid,
                                checksum,
                                Instant.now().minus(1, ChronoUnit.DAYS),
                                contentType,
                                contentDisposition,
                                "private, max-age=60",
                                metadataJson
                        )
                );

        mockMvc.perform(get("/files/{projectFileUid}", projectFileUid))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + checksum + "\""))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, contentType))
                .andExpect(header().string("uploadedBy", "user-77"))
                .andExpect(content().bytes(fileBytes));
    }

    private String sha256Hex(byte[] fileBytes) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var hashBytes = digest.digest(fileBytes);
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 алгоритм недоступен", e);
        }
    }
}
