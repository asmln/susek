package com.asmln.susek.api;

import com.asmln.rest.api.FileApi;
import com.asmln.rest.model.ContentDisposition;
import com.asmln.rest.model.File;
import com.asmln.rest.model.FileStatus;
import com.asmln.rest.model.FileUpdate;
import com.asmln.susek.model.FileDownload;
import com.asmln.susek.model.FileNotChangedDownload;
import com.asmln.susek.model.FileStreamDownload;
import com.asmln.susek.model.FileUpload;
import com.asmln.susek.model.exception.FileBadRequestException;
import com.asmln.susek.service.FileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;

public abstract class AbstractFileController {

	protected ResponseEntity<Resource> fileContent(FileDownload fileContent) {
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

	protected ResponseEntity<Void> fileHead(FileDownload fileContent) {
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

	protected static String normalizeEtag(String etag) {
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