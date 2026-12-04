package com.asmln.susek.api;

import org.springframework.http.HttpHeaders;
import tools.jackson.databind.JsonNode;

public class HttpUtil {
    static public HttpHeaders jsonNodeToHeaders(JsonNode json) {
        HttpHeaders headers = new HttpHeaders();
        if (json != null && json.isObject()) {
            json.properties().forEach(entry -> {
                String headerName = entry.getKey();
                JsonNode valueNode = entry.getValue();
                if (valueNode != null && !valueNode.isNull()) {
                    headers.add(headerName, valueNode.asString());
                }
            });
        }
        return headers;
    }
}
