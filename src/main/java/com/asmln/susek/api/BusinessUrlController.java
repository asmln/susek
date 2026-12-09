package com.asmln.susek.api;

import com.asmln.rest.api.BusinessUrlApi;
import com.asmln.susek.service.FileService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@RestController
public class BusinessUrlController extends AbstractFileController implements BusinessUrlApi {

	private final FileService fileService;

    public BusinessUrlController(FileService fileService) {
        this.fileService = fileService;
    }

	// Переопределяем путь (*businessUrl) чтобы вытащить весь path бизнес-урла
	@GetMapping(path = "/f/{projectUid}/{*businessUrl}", produces = {"*/*", "application/json"})
	@Override
	public ResponseEntity<Resource> downloadFileByBusinessUrl(String projectUid, String businessUrl, String ifNoneMatch) {
		var query = ((ServletRequestAttributes)
				RequestContextHolder.currentRequestAttributes())
				.getRequest().getQueryString();
		if (query != null) {
			businessUrl = businessUrl + "?" + query;
		}
        var fileContent = fileService.downloadFile(
				projectUid,
				HttpUtil.normalizeUrl(businessUrl),
				normalizeEtag(ifNoneMatch)
		);
        return fileContent(fileContent);
	}

	// Переопределяем путь (*businessUrl) чтобы вытащить весь path бизнес-урла
	@RequestMapping(path = "/f/{projectUid}/{*businessUrl}", produces = {"application/json"}, method = RequestMethod.HEAD)
	@Override
	public ResponseEntity<Void> headFileByBusinessUrl(String projectUid, String businessUrl, String ifNoneMatch) {
		HttpServletRequest request = ((ServletRequestAttributes)
				RequestContextHolder.currentRequestAttributes())
				.getRequest();
		var fileContent = fileService.obtainFileMetadata(
				projectUid,
				HttpUtil.normalizeUrl(businessUrl + "?" + request.getQueryString()),
				normalizeEtag(ifNoneMatch)
		);
		return fileHead(fileContent);
	}

}