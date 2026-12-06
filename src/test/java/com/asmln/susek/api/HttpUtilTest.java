package com.asmln.susek.api;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.json.JsonTest;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;

@JsonTest
class HttpUtilTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Успешный маппинг json в HTTP-заголовки")
    void jsonNodeToHeaders() {
        var jsonStr = """
                {
                    "Content-Type": "application/json",
                    "Authorization": "Bearer token123",
                    "X-Custom-Header": "value"
                }
                """;
        var jsonNode = objectMapper.readTree(jsonStr);

        var result = HttpUtil.jsonNodeToHeaders(jsonNode);

        assertEquals(3, result.size());
        assertEquals("application/json", result.getFirst("Content-Type"));
        assertEquals("Bearer token123", result.getFirst("Authorization"));
        assertEquals("value", result.getFirst("X-Custom-Header"));
    }

    @Test
    @DisplayName("Успешная нормализация URL'ов")
    void normalizeUrl() {
        var rawUrl = "ccc/bbb/aaa?b=1&a=2";
        var normalizeUrl = "ccc/bbb/aaa?a=2&b=1";
        assertEquals(normalizeUrl, HttpUtil.normalizeUrl(rawUrl));
        rawUrl = "items?%61_encoded=hello%20world&b_amp=val%26not_param&m_flag&z_param=10&a_plain=first#section?ignored=1&also=2";
        normalizeUrl = "items?%61_encoded=hello%20world&a_plain=first&b_amp=val%26not_param&m_flag&z_param=10#section?ignored=1&also=2";
        assertEquals(normalizeUrl, HttpUtil.normalizeUrl(rawUrl));
        rawUrl = "page#anchor?z=1&a=2";
        normalizeUrl = "page#anchor?z=1&a=2";
        assertEquals(normalizeUrl, HttpUtil.normalizeUrl(rawUrl));
        rawUrl = "search?z=1&&a=x=y=z&=emptyKey&a=2#top";
        normalizeUrl = "search?&=emptyKey&a=x=y=z&a=2&z=1#top";
        assertEquals(normalizeUrl, HttpUtil.normalizeUrl(rawUrl));
    }
}