package com.asmln.susek.api;

import com.asmln.rest.model.ContentDisposition;
import com.asmln.susek.model.FileNotChangedDownload;
import com.asmln.susek.model.FileStreamDownload;
import com.asmln.susek.model.exception.*;
import com.asmln.susek.service.FileService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(BusinessUrlController.class)
public class BusinessUrlControllerTest {
    private static final String PROJECT_UID_ADS = "ads";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private FileService fileService;

    private static TestFile testFile;

    private record TestFile (
            UUID projectFileUid,
            UUID storageFileUid,
            byte[] fileBytes,
            String checksum,
            String checksumAlg,
            String fileName,
            String contentType,
            ContentDisposition contentDisposition,
            String businessUrl,
            String metadata
    ) {}

    @BeforeAll
    static void beforeAll() {
        var fileBytes = "file-binary-content".getBytes(StandardCharsets.UTF_8);
        testFile = new TestFile(
                UUID.randomUUID(),
                UUID.randomUUID(),
                fileBytes,
                sha256Hex(fileBytes),
                "SHA256",
                "file.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                ContentDisposition.INLINE,
                "/getUserImage?a=1",
                "{\"uploadedBy\":\"user-77\"}"
        );
    }

    @Test
    @DisplayName("downloadFileByBusinessUrl - 200. Успешное скачивание файла по бизнес-URL.")
    void downloadFileByBusinessUrl_returns200() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var contentLength = (long) testFile.fileBytes().length;
        var businessUrl = "/test1/test2/test3?b=1&a=2";

        when(fileService.downloadFile(PROJECT_UID_ADS, "/test1/test2/test3?a=2&b=1", null))
                .thenReturn(
                        new FileStreamDownload(
                                new ByteArrayInputStream(testFile.fileBytes()),
                                contentLength,
                                testFile.projectFileUid(),
                                testFile.checksum(),
                                lastModified,
                                testFile.contentType(),
                                testFile.contentDisposition(),
                                "private, max-age=60",
                                metadataJson
                        )
                );

        mockMvc.perform(get("/f/{projectUid}" + businessUrl, PROJECT_UID_ADS))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Project-File-Uid", testFile.projectFileUid().toString()))
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + testFile.checksum() + "\""))
                .andExpect(header().dateValue(HttpHeaders.LAST_MODIFIED, lastModified.toEpochMilli()))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, testFile.contentType()))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, contentLength))
                .andExpect(header().string("uploadedBy", "user-77"))
                .andExpect(content().bytes(testFile.fileBytes()));
    }

    @Test
    @DisplayName("downloadFileByBusinessUrl - 304. Скачивание файла - отвечаем, что результат брать из кэша.")
    void downloadFileByBusinessUrl_returns304() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var cacheControl = "private, max-age=60";
        var businessUrl = "/test1/test2/test3?b=1&a=2";

        when(fileService.downloadFile(PROJECT_UID_ADS, "/test1/test2/test3?a=2&b=1", testFile.checksum()))
                .thenReturn(
                        new FileNotChangedDownload(
                                testFile.projectFileUid(),
                                testFile.checksum(),
                                lastModified,
                                cacheControl,
                                metadataJson
                        )
                );

        mockMvc.perform(
                        get("/f/{projectUid}" + businessUrl, PROJECT_UID_ADS)
                                .header(HttpHeaders.IF_NONE_MATCH, "\"" + testFile.checksum() + "\"")
                )
                .andExpect(status().isNotModified())
                .andExpect(header().string("X-Project-File-Uid", testFile.projectFileUid().toString()))
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + testFile.checksum() + "\""))
                .andExpect(header().dateValue(HttpHeaders.LAST_MODIFIED, lastModified.toEpochMilli()))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, cacheControl))
                .andExpect(header().string("uploadedBy", "user-77"))
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    @DisplayName("downloadFileByBusinessUrl - 404. Файл не найден.")
    void downloadFileByBusinessUrl_returns404ForFileNotFound() throws Exception {
        when(fileService.downloadFile(eq(PROJECT_UID_ADS), anyString(), any()))
                .thenThrow(new ProjectFileNotFoundException("/test1"));
        mockMvc.perform(get("/f/{projectUid}/test1", PROJECT_UID_ADS))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("headFileByBusinessUrl - 200. Успешное скачивание файла по бизнес-URL.")
    void headFileByBusinessUrl_returns200() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var contentLength = (long) testFile.fileBytes().length;
        var businessUrl = "/test1/test2/test3?b=1&a=2";

        when(fileService.obtainFileMetadata(PROJECT_UID_ADS, "/test1/test2/test3?a=2&b=1", null))
                .thenReturn(
                        new FileStreamDownload(
                                null,
                                contentLength,
                                testFile.projectFileUid(),
                                testFile.checksum(),
                                lastModified,
                                testFile.contentType(),
                                testFile.contentDisposition(),
                                "private, max-age=60",
                                metadataJson
                        )
                );

        mockMvc.perform(head("/f/{projectUid}" + businessUrl, PROJECT_UID_ADS))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Project-File-Uid", testFile.projectFileUid().toString()))
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + testFile.checksum() + "\""))
                .andExpect(header().dateValue(HttpHeaders.LAST_MODIFIED, lastModified.toEpochMilli()))
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, testFile.contentType()))
                .andExpect(header().longValue(HttpHeaders.CONTENT_LENGTH, contentLength))
                .andExpect(header().string("uploadedBy", "user-77"))
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    @DisplayName("headFileByBusinessUrl - 304. Скачивание файла - отвечаем, что результат брать из кэша.")
    void headFileByBusinessUrl_returns304() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var cacheControl = "private, max-age=60";
        var businessUrl = "/test1/test2/test3?b=1&a=2";

        when(fileService.obtainFileMetadata(PROJECT_UID_ADS, "/test1/test2/test3?a=2&b=1", testFile.checksum()))
                .thenReturn(
                        new FileNotChangedDownload(
                                testFile.projectFileUid(),
                                testFile.checksum(),
                                lastModified,
                                cacheControl,
                                metadataJson
                        )
                );

        mockMvc.perform(
                        head("/f/{projectUid}" + businessUrl, PROJECT_UID_ADS)
                                .header(HttpHeaders.IF_NONE_MATCH, "\"" + testFile.checksum() + "\"")
                )
                .andExpect(status().isNotModified())
                .andExpect(header().string("X-Project-File-Uid", testFile.projectFileUid().toString()))
                .andExpect(header().string(HttpHeaders.ETAG, "\"" + testFile.checksum() + "\""))
                .andExpect(header().dateValue(HttpHeaders.LAST_MODIFIED, lastModified.toEpochMilli()))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, cacheControl))
                .andExpect(header().string("uploadedBy", "user-77"))
                .andExpect(content().bytes(new byte[0]));
    }

    @Test
    @DisplayName("headFileByBusinessUrl - 404. Файл не найден.")
    void headFileByBusinessUrl_returns404ForFileNotFound() throws Exception {
        when(fileService.obtainFileMetadata(eq(PROJECT_UID_ADS), anyString(), any()))
                .thenThrow(new ProjectFileNotFoundException("/test1"));
        mockMvc.perform(head("/f/{projectUid}/test1", PROJECT_UID_ADS))
                .andExpect(status().isNotFound());
    }

    private static String sha256Hex(byte[] fileBytes) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var hashBytes = digest.digest(fileBytes);
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 алгоритм недоступен", e);
        }
    }
}
