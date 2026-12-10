package com.asmln.susek.api;

import com.asmln.rest.api.FileApi;
import com.asmln.rest.model.*;
import com.asmln.rest.model.ContentDisposition;
import com.asmln.susek.model.FileUpload;
import com.asmln.susek.model.exception.FileBadRequestException;
import com.asmln.susek.service.FileService;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.UUID;

@RestController
public class FileController extends AbstractFileController implements FileApi {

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
	public ResponseEntity<ProjectFile> uploadFile(
			MultipartFile file, String projectUid, String businessUrl, String filename, String contentType,
			ContentDisposition contentDisposition, String cacheControl, JsonNode metadata
	) {
		if (file.isEmpty()) {
			throw new FileBadRequestException("Файл не должен быть пустым");
		}
		try (InputStream inputStream = file.getInputStream()) {
			var fileUpload = FileUpload.from(
					file,
					inputStream,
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
		} catch (IOException e) {
			throw new FileBadRequestException("Поток не передан");
		}
	}

	@Override
	public ResponseEntity<Resource> downloadFileByUid(UUID projectFileUid, String ifNoneMatch) {
		var fileContent = fileService.downloadFile(projectFileUid, normalizeEtag(ifNoneMatch));
		return fileContent(fileContent);
	}

	@Override
	public ResponseEntity<Void> headFileByUid(UUID projectFileUid, String ifNoneMatch) {
		var fileContent = fileService.obtainFileMetadata(projectFileUid, normalizeEtag(ifNoneMatch));
		return fileHead(fileContent);
	}

	@Override
	public ResponseEntity<ProjectFile> updateFile(UUID projectFileUid, FileUpdate fileUpdate) {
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
	public ResponseEntity<ProjectFile> getFileInfo(UUID projectFileUid) {
		var file = fileService.obtainFile(projectFileUid);
		return ResponseEntity.ok()
				.body(file);
	}

}