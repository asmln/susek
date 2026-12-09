package com.asmln.susek.api;

import com.asmln.rest.model.*;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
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
        var fileBytes = "avatar-binary-content".getBytes(StandardCharsets.UTF_8);
        testFile = new TestFile(
                UUID.randomUUID(),
                UUID.randomUUID(),
                fileBytes,
                sha256Hex(fileBytes),
                "SHA256",
                "avatar.jpg",
                MediaType.IMAGE_JPEG_VALUE,
                ContentDisposition.INLINE,
                "getUserImage?a=1",
                "{\"uploadedBy\":\"user-77\"}"
        );
    }

    @Test
    @DisplayName("uploadFile - 200. Успешная загрузка файла.")
    void uploadFile_returns200() throws Exception {
        var file = new MockMultipartFile(
                "file", testFile.fileName(), testFile.contentType(), testFile.fileBytes()
        );
        when(fileService.uploadFile(any()))
                .thenReturn(
                        new File(
                                testFile.projectFileUid(),
                                PROJECT_UID_ADS,
                                testFile.businessUrl(),
                                testFile.fileName(),
                                testFile.contentType(),
                                testFile.contentDisposition(),
                                null,
                                objectMapper.readTree(testFile.metadata()),
                                FileStatus.ACTIVE,
                                0,
                                Instant.now(),
                                Instant.now(),
                                null,
                                null,
                                new StorageFile(
                                        testFile.storageFileUid(),
                                        file.getSize(),
                                        testFile.checksum(),
                                        testFile.checksumAlg(),
                                        testFile.contentType(),
                                        Instant.now()
                                )
                        )
                );

        mockMvc.perform(multipart("/files")
                        .file(file)
                        .param("projectUid", PROJECT_UID_ADS)
                        .param("businessUrl", testFile.businessUrl())
                        .param("filename", testFile.fileName())
                        .param("contentDisposition", testFile.contentDisposition().getValue())
                        .param("contentType", testFile.contentType())
                        .param("cacheControl", "")
                        .param("metadata", testFile.metadata()))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.LOCATION, "/files/" + testFile.projectFileUid()))
                .andExpect(jsonPath("$.projectFileUid").value(testFile.projectFileUid().toString()))
                .andExpect(jsonPath("$.projectUid").value(PROJECT_UID_ADS))
                .andExpect(jsonPath("$.status").value(FileStatus.ACTIVE.getValue()))
                .andExpect(jsonPath("$.businessUrl").value(testFile.businessUrl()))
                .andExpect(jsonPath("$.storage.checksumAlg").value(testFile.checksumAlg()))
                .andExpect(jsonPath("$.storage.checksum").value(testFile.checksum()))
                .andReturn();
    }

    @Test
    @DisplayName("uploadFile - 400. Для исключения в процессе загрузки файла.")
    void uploadFile_returns400ForIOException() throws Exception {
        var file = mock(MockMultipartFile.class);
        when(file.getInputStream()).thenThrow(new IOException("boom"));
        mockMvc.perform(multipart("/files")
                    .file(file)
                    .param("projectUid", PROJECT_UID_ADS)
                    .param("businessUrl", testFile.businessUrl())
                    .param("filename", testFile.fileName())
                    .param("contentDisposition", testFile.contentDisposition().getValue())
                    .param("contentType", testFile.contentType())
                    .param("cacheControl", "")
                    .param("metadata", testFile.metadata()))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("uploadFile - 404. Project не найден.")
    void uploadFile_returns404ForProjectNotFound() throws Exception {
        var file = new MockMultipartFile(
                "file", testFile.fileName(), testFile.contentType(), testFile.fileBytes()
        );
        when(fileService.uploadFile(any())).thenThrow(new ProjectNotFoundException(PROJECT_UID_ADS));
        mockMvc.perform(multipart("/files")
                        .file(file)
                        .param("projectUid", PROJECT_UID_ADS)
                        .param("businessUrl", testFile.businessUrl())
                        .param("filename", testFile.fileName())
                        .param("contentDisposition", testFile.contentDisposition().getValue())
                        .param("contentType", testFile.contentType())
                        .param("cacheControl", "")
                        .param("metadata", testFile.metadata()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("uploadFile - 410. Project удалён.")
    void uploadFile_returns410ForProjectGone() throws Exception {
        var file = new MockMultipartFile(
                "file", testFile.fileName(), testFile.contentType(), testFile.fileBytes()
        );
        when(fileService.uploadFile(any())).thenThrow(new ProjectGoneException(PROJECT_UID_ADS));
        mockMvc.perform(multipart("/files")
                        .file(file)
                        .param("projectUid", PROJECT_UID_ADS)
                        .param("businessUrl", testFile.businessUrl())
                        .param("filename", testFile.fileName())
                        .param("contentDisposition", testFile.contentDisposition().getValue())
                        .param("contentType", testFile.contentType())
                        .param("cacheControl", "")
                        .param("metadata", testFile.metadata()))
                .andExpect(status().isGone());
    }

    @Test
    @DisplayName("uploadFile - 409. Конфликт URL'ов.")
    void uploadFile_returns409ForConflictUrlTaken() throws Exception {
        var file = new MockMultipartFile(
                "file", testFile.fileName(), testFile.contentType(), testFile.fileBytes()
        );
        when(fileService.uploadFile(any())).thenThrow(new ConflictUrlTakenException(testFile.businessUrl()));
        mockMvc.perform(multipart("/files")
                        .file(file)
                        .param("projectUid", PROJECT_UID_ADS)
                        .param("businessUrl", testFile.businessUrl())
                        .param("filename", testFile.fileName())
                        .param("contentDisposition", testFile.contentDisposition().getValue())
                        .param("contentType", testFile.contentType())
                        .param("cacheControl", "")
                        .param("metadata", testFile.metadata()))
                .andExpect(status().isConflict());
    }

    @Test
    @DisplayName("downloadFileByUid - 200. Успешное скачивание файла.")
    void downloadFileByUid_returns200() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var contentLength = (long) testFile.fileBytes().length;

        when(fileService.downloadFile(testFile.projectFileUid(), null))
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

        mockMvc.perform(get("/files/{projectFileUid}", testFile.projectFileUid()))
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
    @DisplayName("downloadFileByUid - 304. Скачивание файла - отвечаем, что результат брать из кэша.")
    void downloadFileByUid_returns304() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var cacheControl = "private, max-age=60";

        when(fileService.downloadFile(testFile.projectFileUid(), testFile.checksum()))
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
                    get("/files/{projectFileUid}", testFile.projectFileUid())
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
    @DisplayName("downloadFileByUid - 404. Файл не найден.")
    void downloadFileByUid_returns404ForFileNotFound() throws Exception {
        when(fileService.downloadFile(testFile.projectFileUid(), null)).thenThrow(new ProjectFileNotFoundException(testFile.projectFileUid().toString()));
        mockMvc.perform(get("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("downloadFileByUid - 410. Файл удалён.")
    void downloadFileByUid_returns410ForFileGone() throws Exception {
        when(fileService.downloadFile(testFile.projectFileUid(), null)).thenThrow(new ProjectFileGoneException(testFile.projectFileUid().toString()));
        mockMvc.perform(get("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isGone());
    }

    @Test
    @DisplayName("headFileByUid - 200. Возврат метаданных файла.")
    void headFileByUid_returns200() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var contentLength = (long) testFile.fileBytes().length;

        when(fileService.obtainFileMetadata(testFile.projectFileUid(), null))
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

        mockMvc.perform(head("/files/{projectFileUid}", testFile.projectFileUid()))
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
    @DisplayName("headFileByUid - 304. Возврат метаданных файла для 304.")
    void headFileByUid_returns304() throws Exception {
        var metadataJson = objectMapper.readTree("{\"uploadedBy\":\"user-77\"}");
        var lastModified = Instant.now().minus(1, ChronoUnit.DAYS);
        var cacheControl = "private, max-age=60";

        when(fileService.obtainFileMetadata(testFile.projectFileUid(), testFile.checksum()))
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
                        head("/files/{projectFileUid}", testFile.projectFileUid())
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
    @DisplayName("headFileByUid - 404. Файл не найден.")
    void headFileByUid_returns404ForFileNotFound() throws Exception {
        when(fileService.obtainFileMetadata(testFile.projectFileUid(), null))
                .thenThrow(new ProjectFileNotFoundException(testFile.projectFileUid().toString()));
        mockMvc.perform(head("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("headFileByUid - 410. Файл удалён.")
    void headFileByUid_returns410ForFileGone() throws Exception {
        when(fileService.obtainFileMetadata(testFile.projectFileUid(), null))
                .thenThrow(new ProjectFileGoneException(testFile.projectFileUid().toString()));
        mockMvc.perform(head("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isGone());
    }

    @Test
    @DisplayName("updateFile - 200. Успешное изменение статуса файла.")
    void updateFile_returns200ForStatusUpdate() throws Exception {
        when(fileService.updateFile(any()))
                .thenReturn(
                        new File(
                                testFile.projectFileUid(),
                                PROJECT_UID_ADS,
                                testFile.businessUrl(),
                                testFile.fileName(),
                                testFile.contentType(),
                                testFile.contentDisposition(),
                                null,
                                objectMapper.readTree(testFile.metadata()),
                                FileStatus.INACTIVE,
                                0,
                                Instant.now(),
                                Instant.now(),
                                null,
                                null,
                                new StorageFile(
                                        testFile.storageFileUid(),
                                        10L,
                                        testFile.checksum(),
                                        testFile.checksumAlg(),
                                        testFile.contentType(),
                                        Instant.now()
                                )
                        )
                );

        mockMvc.perform(patch("/files/{projectFileUid}", testFile.projectFileUid())
                    .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + FileStatus.INACTIVE.getValue() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectFileUid").value(testFile.projectFileUid().toString()))
                .andExpect(jsonPath("$.projectUid").value(PROJECT_UID_ADS))
                .andExpect(jsonPath("$.status").value(FileStatus.INACTIVE.getValue()))
                .andExpect(jsonPath("$.businessUrl").value(testFile.businessUrl()))
                .andExpect(jsonPath("$.storage.checksumAlg").value(testFile.checksumAlg()))
                .andExpect(jsonPath("$.storage.checksum").value(testFile.checksum()));
    }

    @Test
    @DisplayName("updateFile - 400. Нельзя менять статус на DELETED через patch.")
    void updateFile_returns400ForStatusDeleted() throws Exception {
        mockMvc.perform(patch("/files/{projectFileUid}", testFile.projectFileUid())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + FileStatus.DELETED.getValue() + "\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("updateFile - 404. Попытка обновить несуществующий файл.")
    void updateFile_returns404ForFileNotFound() throws Exception {
        when(fileService.updateFile(any()))
                .thenThrow(new ProjectFileNotFoundException(testFile.projectFileUid().toString()));

        mockMvc.perform(patch("/files/{projectFileUid}", testFile.projectFileUid())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + FileStatus.INACTIVE.getValue() + "\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("updateFile - 410. Попытка обновить удалённый файл.")
    void updateFile_returns410ForFileGone() throws Exception {
        when(fileService.updateFile(any()))
                .thenThrow(new ProjectFileGoneException(testFile.projectFileUid().toString()));

        mockMvc.perform(patch("/files/{projectFileUid}", testFile.projectFileUid())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + FileStatus.INACTIVE.getValue() + "\"}"))
                .andExpect(status().isGone());
    }

    @Test
    @DisplayName("deleteFile - 204. Успешное удаление (даже два раза).")
    void deleteFile_returns204() throws Exception {
        mockMvc.perform(delete("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("deleteFile - 404. Попытка удалить несуществующий файл.")
    void deleteFile_returns404ForFileNotFound() throws Exception {
        when(fileService.updateFile(any()))
                .thenThrow(new ProjectFileNotFoundException(testFile.projectFileUid().toString()));

        mockMvc.perform(delete("/files/{projectFileUid}", testFile.projectFileUid()))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("getFileInfo - 200. Успешное предоставление полной информации о файле.")
    void getFileInfo_returns200() throws Exception {
        when(fileService.obtainFile(any()))
                .thenReturn(
                        new File(
                                testFile.projectFileUid(),
                                PROJECT_UID_ADS,
                                testFile.businessUrl(),
                                testFile.fileName(),
                                testFile.contentType(),
                                testFile.contentDisposition(),
                                null,
                                objectMapper.readTree(testFile.metadata()),
                                FileStatus.INACTIVE,
                                0,
                                Instant.now(),
                                Instant.now(),
                                null,
                                null,
                                new StorageFile(
                                        testFile.storageFileUid(),
                                        10L,
                                        testFile.checksum(),
                                        testFile.checksumAlg(),
                                        testFile.contentType(),
                                        Instant.now()
                                )
                        )
                );

        mockMvc.perform(get("/files/{projectFileUid}/info", testFile.projectFileUid()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectFileUid").value(testFile.projectFileUid().toString()))
                .andExpect(jsonPath("$.projectUid").value(PROJECT_UID_ADS))
                .andExpect(jsonPath("$.status").value(FileStatus.INACTIVE.getValue()))
                .andExpect(jsonPath("$.businessUrl").value(testFile.businessUrl()))
                .andExpect(jsonPath("$.storage.checksumAlg").value(testFile.checksumAlg()))
                .andExpect(jsonPath("$.storage.checksum").value(testFile.checksum()));
    }

    @Test
    @DisplayName("getFileInfo - 404. Попытка получить информацию по несуществующему файлу.")
    void getFileInfo_returns404ForFileNotFound() throws Exception {
        when(fileService.obtainFile(any()))
                .thenThrow(new ProjectFileNotFoundException(testFile.projectFileUid().toString()));

        mockMvc.perform(get("/files/{projectFileUid}/info", testFile.projectFileUid()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("getFileInfo - 410. Попытка получить информацию по удалённому файлу.")
    void getFileInfo_returns410ForFileGone() throws Exception {
        when(fileService.obtainFile(any()))
                .thenThrow(new ProjectFileGoneException(testFile.projectFileUid().toString()));

        mockMvc.perform(get("/files/{projectFileUid}/info", testFile.projectFileUid()))
                .andExpect(status().isGone());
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
