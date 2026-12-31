package com.followup.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.followup.common.ApiException;
import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class FormValidator {

    public void validate(JsonNode formSchema, JsonNode answers) {
        if (answers == null || !answers.isObject()) {
            throw ApiException.badRequest("answers 必须是对象");
        }
        JsonNode fields = formSchema == null ? null : formSchema.get("fields");
        if (fields == null || !fields.isArray()) {
            return;
        }
        for (JsonNode field : fields) {
            String key = field.path("key").asText();
            String label = field.path("label").asText(key);
            String type = field.path("type").asText();
            boolean required = field.path("required").asBoolean(false);
            JsonNode value = answers.get(key);
            if (value == null || value.isNull() || (value.isTextual() && value.asText().isBlank())) {
                if (required) {
                    throw ApiException.badRequest(label + "为必填项");
                }
                continue;
            }
            switch (type) {
                case "number" -> validateNumber(field, value, label);
                case "single_select" -> validateSingleSelect(field, value, label);
                case "multi_select" -> validateMultiSelect(field, value, label);
                default -> {
                    // M0 fixed templates only use the three scalar/selection types above.
                }
            }
        }
    }

    private void validateNumber(JsonNode field, JsonNode value, String label) {
        if (!value.isNumber()) {
            throw ApiException.badRequest(label + "必须是数字");
        }
        BigDecimal number = value.decimalValue();
        if (field.has("min") && number.compareTo(field.get("min").decimalValue()) < 0) {
            throw ApiException.badRequest(label + "低于允许范围");
        }
        if (field.has("max") && number.compareTo(field.get("max").decimalValue()) > 0) {
            throw ApiException.badRequest(label + "超出允许范围");
        }
    }

    private void validateSingleSelect(JsonNode field, JsonNode value, String label) {
        if (!value.isTextual() || !optionValues(field).contains(value.asText())) {
            throw ApiException.badRequest(label + "选项不合法");
        }
    }

    private void validateMultiSelect(JsonNode field, JsonNode value, String label) {
        if (!value.isArray()) {
            throw ApiException.badRequest(label + "必须是数组");
        }
        if (field.path("required").asBoolean(false) && value.isEmpty()) {
            throw ApiException.badRequest(label + "至少选择一项");
        }
        Set<String> allowed = optionValues(field);
        boolean containsNone = false;
        for (JsonNode item : value) {
            if (!item.isTextual() || !allowed.contains(item.asText())) {
                throw ApiException.badRequest(label + "包含不合法选项");
            }
            if ("none".equals(item.asText())) {
                containsNone = true;
            }
        }
        if (containsNone && value.size() > 1) {
            throw ApiException.badRequest("“无明显不适”不能与其他症状同时选择");
        }
    }

    private Set<String> optionValues(JsonNode field) {
        Set<String> values = new HashSet<>();
        JsonNode options = field.get("options");
        if (options != null && options.isArray()) {
            options.forEach(option -> values.add(option.path("value").asText()));
        }
        return values;
    }
}
