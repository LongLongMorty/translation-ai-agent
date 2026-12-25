package cn.net.hbl.ai.translation.service.agent.tool;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 工具参数读取与校验辅助
 *
 * @author hbl
 * @version 1.0.0
 */
public final class ToolInput {

    private ToolInput() {
    }

    public static Map<String, Object> safe(Map<String, Object> input) {
        return input == null ? Collections.emptyMap() : input;
    }

    public static String requiredString(Map<String, Object> input, String key) {
        Map<String, Object> in = safe(input);
        Object v = in.get(key);
        if (v == null || String.valueOf(v).trim().isEmpty()) {
            throw new IllegalArgumentException("缺少必填参数: " + key);
        }
        return String.valueOf(v).trim();
    }

    public static String optionalString(Map<String, Object> input, String key, String defaultValue) {
        Object v = safe(input).get(key);
        if (v == null) {
            return defaultValue;
        }
        String s = String.valueOf(v).trim();
        return s.isEmpty() ? defaultValue : s;
    }

    public static Integer optionalInt(Map<String, Object> input, String key, Integer defaultValue) {
        Object v = safe(input).get(key);
        if (v == null) {
            return defaultValue;
        }
        if (v instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(v).trim());
        } catch (NumberFormatException ex) {
            return defaultValue;
        }
    }

    public static Boolean optionalBoolean(Map<String, Object> input, String key, Boolean defaultValue) {
        Object v = safe(input).get(key);
        if (v == null) {
            return defaultValue;
        }
        if (v instanceof Boolean b) {
            return b;
        }
        String s = String.valueOf(v).trim();
        if ("true".equalsIgnoreCase(s) || "1".equals(s)) {
            return true;
        }
        if ("false".equalsIgnoreCase(s) || "0".equals(s)) {
            return false;
        }
        return defaultValue;
    }

    /**
     * 构造 JSON Schema：type=object + properties + required
     */
    public static Map<String, Object> schema(Map<String, Object> properties, String... required) {
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        if (required != null && required.length > 0) {
            schema.put("required", java.util.Arrays.asList(required));
        }
        return schema;
    }

    /** 属性描述辅助：字符串类型 */
    public static Map<String, Object> stringProp(String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "string");
        p.put("description", description);
        return p;
    }

    /** 属性描述辅助：整型 */
    public static Map<String, Object> intProp(String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "integer");
        p.put("description", description);
        return p;
    }

    /** 属性描述辅助：布尔型 */
    public static Map<String, Object> booleanProp(String description) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("type", "boolean");
        p.put("description", description);
        return p;
    }
}
