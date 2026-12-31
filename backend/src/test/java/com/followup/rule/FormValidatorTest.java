package com.followup.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.followup.common.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FormValidatorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final FormValidator validator = new FormValidator();
    private final JsonNode schema = read("""
            {
              "fields": [
                {"key":"temperature","label":"今日最高体温","type":"number","min":35.0,"max":42.5,"required":true},
                {"key":"symptoms","label":"症状","type":"multi_select","required":true,
                  "options":[{"value":"none"},{"value":"bleeding"}]}
              ]
            }
            """);

    @Test
    void requiredFieldIsRejected() {
        JsonNode answers = read("""
                {"symptoms":["none"]}
                """);

        assertThatThrownBy(() -> validator.validate(schema, answers))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("必填");
    }

    @Test
    void outOfRangeNumberIsRejected() {
        JsonNode answers = read("""
                {"temperature":43.0,"symptoms":["none"]}
                """);

        assertThatThrownBy(() -> validator.validate(schema, answers))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("范围");
    }

    @Test
    void validAnswersPass() {
        JsonNode answers = read("""
                {"temperature":36.8,"symptoms":["none"]}
                """);

        validator.validate(schema, answers);
    }

    @Test
    void noneCannotBeCombinedWithOtherSymptoms() {
        JsonNode answers = read("""
                {"temperature":36.8,"symptoms":["none","bleeding"]}
                """);

        assertThatThrownBy(() -> validator.validate(schema, answers))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("无明显不适");
    }

    private JsonNode read(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
