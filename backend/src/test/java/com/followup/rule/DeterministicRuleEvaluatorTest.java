package com.followup.rule;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicRuleEvaluatorTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DeterministicRuleEvaluator evaluator = new DeterministicRuleEvaluator();

    @Test
    void highFeverAndBleedingProduceHighPriority() throws Exception {
        JsonNode answers = objectMapper.readTree("""
                {"temperature":38.6,"painScore":4,"symptoms":["bleeding"],"medicationAdherence":"yes"}
                """);

        RuleEvaluation evaluation = evaluator.evaluate(answers);

        assertThat(evaluation.priority()).isEqualTo("HIGH");
        assertThat(evaluation.needsFollowup()).isTrue();
        assertThat(evaluation.hits()).extracting(RuleHit::ruleCode)
                .containsExactly("R001_HIGH_FEVER", "R003_DANGER_SYMPTOM");
    }

    @Test
    void severePainProducesHighPriority() throws Exception {
        JsonNode answers = objectMapper.readTree("""
                {"temperature":36.8,"painScore":7,"symptoms":["none"],"medicationAdherence":"yes"}
                """);

        RuleEvaluation evaluation = evaluator.evaluate(answers);

        assertThat(evaluation.priority()).isEqualTo("HIGH");
        assertThat(evaluation.hits()).extracting(RuleHit::ruleCode).containsExactly("R002_SEVERE_PAIN");
    }

    @Test
    void abnormalBloodPressureIsMediumWithReportedValues() throws Exception {
        JsonNode answers = objectMapper.readTree("""
                {"temperature":36.8,"bpSys":168,"bpDia":102,"weight":62.0}
                """);

        RuleEvaluation evaluation = evaluator.evaluate(answers);

        assertThat(evaluation.priority()).isEqualTo("MEDIUM");
        assertThat(evaluation.needsFollowup()).isTrue();
        assertThat(evaluation.hits()).singleElement().satisfies(hit -> {
            assertThat(hit.ruleCode()).isEqualTo("R004_BP_ABNORMAL");
            assertThat(hit.reason()).contains("168").contains("102");
        });
    }

    @Test
    void poorRecoveryAndNoMedicationProduceMediumPriority() throws Exception {
        JsonNode answers = objectMapper.readTree("""
                {"temperature":36.8,"painScore":2,"symptoms":["none"],"recoveryFeel":"poor","medicationAdherence":"no"}
                """);

        RuleEvaluation evaluation = evaluator.evaluate(answers);

        assertThat(evaluation.priority()).isEqualTo("MEDIUM");
        assertThat(evaluation.hits()).singleElement()
                .extracting(RuleHit::ruleCode).isEqualTo("R005_POOR_RECOVERY");
    }

    @Test
    void normalAnswersAreLowAndDoNotNeedFollowUp() throws Exception {
        JsonNode answers = objectMapper.readTree("""
                {"temperature":36.8,"painScore":2,"symptoms":["none"],"medicationAdherence":"yes"}
                """);

        RuleEvaluation evaluation = evaluator.evaluate(answers);

        assertThat(evaluation.priority()).isEqualTo("LOW");
        assertThat(evaluation.needsFollowup()).isFalse();
        assertThat(evaluation.hits()).isEmpty();
    }
}
