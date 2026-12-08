package com.asmln.susek.api;

import com.asmln.rest.api.FileApi;
import com.asmln.rest.model.*;
import com.asmln.rest.model.ContentDisposition;
import com.asmln.susek.model.FileNotChangedDownload;
import com.asmln.susek.model.FileStreamDownload;
import com.asmln.susek.model.FileUpload;
import com.asmln.susek.model.exception.FileBadRequestException;
import com.asmln.susek.service.FileService;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;

@RestController
public class FileController implements FileApi {

	private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    @Override
	/*
	Грустная история с multipart/form-data.
	Для такого типа openapi-processor-spring делает все параметры обязательными и @NotNull.
	У нас явно есть необязательные параметры (обязательны в спецификации [file, projectUid, businessUrl, filename, contentType, contentDisposition]).
	Делаем так:
	- cacheControl == '' - значит null
	- metadata == '{}' - значит null
	 */
	public ResponseEntity<File> uploadFile(
			MultipartFile file, String projectUid, String businessUrl, String filename, String contentType,
			ContentDisposition contentDisposition, String cacheControl, JsonNode metadata
	) {
		try {
			var fileUpload = FileUpload.from(
					file,
					file.getInputStream(),
					projectUid,
					HttpUtil.normalizeUrl(businessUrl),
					filename,
					contentType,
					contentDisposition,
					cacheControl.isBlank() ? null : cacheControl,
					metadata.isObject() && metadata.isEmpty() ? null : metadata
			);
			var fileResult = fileService.uploadFile(fileUpload);
			URI location = URI.create("/files/" + fileResult.projectFileUid());
			return ResponseEntity.ok()
					.header(HttpHeaders.LOCATION, location.toString())
					.body(fileResult);
		} catch (IOException ex) {
			throw new FileBadRequestException("Поток не передан");
		}
	}

	@Override
	public ResponseEntity<Resource> downloadFileByUid(UUID projectFileUid, String ifNoneMatch) {
		var fileContent = fileService.downloadFile(projectFileUid, normalizeEtag(ifNoneMatch));
		return switch (fileContent) {
			case FileStreamDownload fsd -> ResponseEntity.ok()
                    .header("X-Project-File-Uid", fsd.projectFileUid().toString())
                    .lastModified(fsd.updatedAt())
                    .header(HttpHeaders.CACHE_CONTROL, fsd.cacheControl())
                    .header(HttpHeaders.CONTENT_DISPOSITION, fsd.contentDisposition().getValue())
					.headers(HttpUtil.jsonNodeToHeaders(fsd.metadata()))
                    .eTag(fsd.checksum())
                    .contentType(MediaType.parseMediaType(fsd.contentType()))
					.contentLength(fsd.size())
                    .body(new InputStreamResource(fsd.content()));
            case FileNotChangedDownload fnd -> ResponseEntity.status(HttpStatus.NOT_MODIFIED)
					.header("X-Project-File-Uid", fnd.projectFileUid().toString())
					.header(HttpHeaders.CACHE_CONTROL, fnd.cacheControl())
					.lastModified(fnd.updatedAt())
					.headers(HttpUtil.jsonNodeToHeaders(fnd.metadata()))
					.eTag(fnd.checksum())
					.build();
        };
	}

	@Override
	public ResponseEntity<Void> headFileByUid(UUID projectFileUid, String ifNoneMatch) {
		var fileContent = fileService.obtainFileMetadata(projectFileUid, normalizeEtag(ifNoneMatch));
		return switch (fileContent) {
			case FileStreamDownload fsd -> ResponseEntity.ok()
					.header("X-Project-File-Uid", fsd.projectFileUid().toString())
					.lastModified(fsd.updatedAt())
					.header(HttpHeaders.CACHE_CONTROL, fsd.cacheControl())
					.header(HttpHeaders.CONTENT_DISPOSITION, fsd.contentDisposition().getValue())
					.headers(HttpUtil.jsonNodeToHeaders(fsd.metadata()))
					.eTag(fsd.checksum())
					.contentType(MediaType.parseMediaType(fsd.contentType()))
					.contentLength(fsd.size())
					.build();
			case FileNotChangedDownload fnd -> ResponseEntity.status(HttpStatus.NOT_MODIFIED)
					.header("X-Project-File-Uid", fnd.projectFileUid().toString())
					.header(HttpHeaders.CACHE_CONTROL, fnd.cacheControl())
					.lastModified(fnd.updatedAt())
					.headers(HttpUtil.jsonNodeToHeaders(fnd.metadata()))
					.eTag(fnd.checksum())
					.build();
		};
	}

	@Override
	public ResponseEntity<File> updateFile(UUID projectFileUid, FileUpdate fileUpdate) {
		if (FileStatus.DELETED.equals(fileUpdate.status())) {
			throw new FileBadRequestException("Нельзя установить статус DELETED. Воспользуйтесь методом DELETE.");
		}
		var file = fileService.updateFile(fileUpdate);
		return ResponseEntity.ok()
				.body(file);
	}

	@Override
	public ResponseEntity<Void> deleteFile(UUID projectFileUid) {
		fileService.deleteFile(projectFileUid);
		return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
	}

	@Override
	public ResponseEntity<File> getFileInfo(UUID projectFileUid) {
		var file = fileService.obtainFile(projectFileUid);
		return ResponseEntity.ok()
				.body(file);
	}

	@Override
	public ResponseEntity<Resource> downloadFileByBusinessUrl(String projectUid, String businessUrl, String ifNoneMatch) {
		return null;
	}

	@Override
	public ResponseEntity<Void> headFileByBusinessUrl(String projectUid, String businessUrl, String ifNoneMatch) {
		return null;
	}

	@Override
	public ResponseEntity<File> replaceFileByBusinessUrl(String projectUid, String businessUrl, String ifMatch, String xFileFilename, String xContentType, ContentDisposition xDisposition, String xCacheControl, Resource body) {
		return null;
	}

	private static String normalizeEtag(String etag) {
		if (etag == null) {
			return null;
		}
		var value = etag.trim();
		if (value.startsWith("W/")) {          // слабый ETag
			value = value.substring(2);
		}
		if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
			value = value.substring(1, value.length() - 1);
		}
		return value.isEmpty() ? null : value;
	}

}