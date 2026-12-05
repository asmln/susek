package com.asmln.susek.api;

import org.springframework.http.HttpHeaders;
import tools.jackson.databind.JsonNode;

import java.util.Arrays;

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

    static public String normalizeUrl(String url) {
        int q = url.indexOf('?');
        if (q < 0) return url;

        int amp = url.indexOf('&', q + 1);
        if (amp < 0) return url;

        int hash = url.indexOf('#');
        if (hash >= 0 && (hash < amp || hash < q)) return url;

        int end = hash < 0 ? url.length() : hash;

        String[] params = url.substring(q + 1, end).split("&");
        Arrays.sort(params, (a, b) -> {
            int ia = a.indexOf('='), ib = b.indexOf('=');
            return a.substring(0, ia < 0 ? a.length() : ia)
                    .compareTo(b.substring(0, ib < 0 ? b.length() : ib));
        });

        return url.substring(0, q + 1) + String.join("&", params) + url.substring(end);
    }
}
