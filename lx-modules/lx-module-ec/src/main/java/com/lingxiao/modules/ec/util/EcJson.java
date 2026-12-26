package com.lingxiao.modules.ec.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lingxiao.common.core.enums.ErrorCode;
import com.lingxiao.common.core.exception.ServiceException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 电商模块多值字段的 JSON 读写。JSON 以文本存库，不用数据库的 JSON 类型。 */
public final class EcJson {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private EcJson() {
    }

    public static String write(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new ServiceException(ErrorCode.FAIL, "数据格式转换失败");
        }
    }

    public static <T> List<T> readList(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            return new ArrayList<>();
        }
        try {
            List<T> list = MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
            return list == null ? new ArrayList<>() : list;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public static List<Long> readLongs(String json) {
        return readList(json, Long.class);
    }

    public static List<String> readStrings(String json) {
        return readList(json, String.class);
    }

    /** 空列表落库为 NULL，避免存 "[]"。 */
    public static String writeList(List<?> list) {
        return list == null || list.isEmpty() ? null : write(list);
    }

    /** null 安全：把可能为 null 的列表当成空列表遍历。 */
    public static <T> List<T> orEmpty(List<T> list) {
        return list == null ? Collections.<T>emptyList() : list;
    }
}
