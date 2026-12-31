package com.followup.rule;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class DeterministicRuleEvaluator implements RuleEvaluator {

    private static final BigDecimal HIGH_FEVER = new BigDecimal("38.0");
    private static final BigDecimal SEVERE_PAIN = new BigDecimal("7");
    private static final BigDecimal BP_SYS_HIGH = new BigDecimal("160");
    private static final BigDecimal BP_SYS_LOW = new BigDecimal("90");
    private static final BigDecimal BP_DIA_HIGH = new BigDecimal("100");

    private static final Set<String> DANGER_SYMPTOMS = Set.of("bleeding", "dyspnea", "chest_pain");
    private static final java.util.Map<String, String> SYMPTOM_LABELS = java.util.Map.of(
            "bleeding", "伤口渗血/渗液",
            "dyspnea", "胸闷/呼吸困难",
            "chest_pain", "胸痛"
    );

    @Override
    public RuleEvaluation evaluate(JsonNode answers) {
        List<RuleHit> hits = new ArrayList<>();
        BigDecimal temperature = number(answers, "temperature");
        if (temperature != null && temperature.compareTo(HIGH_FEVER) >= 0) {
            hits.add(new RuleHit(
                    "R001_HIGH_FEVER",
                    "HIGH",
                    "体温 " + plain(temperature) + "℃ ≥ 38.0℃ 红线阈值"
            ));
        }

        BigDecimal painScore = number(answers, "painScore");
        if (painScore != null && painScore.compareTo(SEVERE_PAIN) >= 0) {
            hits.add(new RuleHit(
                    "R002_SEVERE_PAIN",
                    "HIGH",
                    "疼痛评分 " + plain(painScore) + " 分 ≥ 7 分红线阈值"
            ));
        }

        JsonNode symptoms = answers == null ? null : answers.get("symptoms");
        if (symptoms != null && symptoms.isArray()) {
            List<String> dangerous = new ArrayList<>();
            for (JsonNode symptom : symptoms) {
                if (symptom.isTextual() && DANGER_SYMPTOMS.contains(symptom.asText())) {
                    dangerous.add(symptom.asText());
                }
            }
            if (!dangerous.isEmpty()) {
                String labels = dangerous.stream()
                        .map(code -> SYMPTOM_LABELS.getOrDefault(code, code))
                        .collect(Collectors.joining("、"));
                hits.add(new RuleHit(
                        "R003_DANGER_SYMPTOM",
                        "HIGH",
                        "患者勾选高危症状：" + labels
                ));
            }
        }

        BigDecimal bpSys = number(answers, "bpSys");
        BigDecimal bpDia = number(answers, "bpDia");
        boolean bpAbnormal = (bpSys != null
                && (bpSys.compareTo(BP_SYS_HIGH) >= 0 || bpSys.compareTo(BP_SYS_LOW) < 0))
                || (bpDia != null && bpDia.compareTo(BP_DIA_HIGH) >= 0);
        if (bpAbnormal) {
            hits.add(new RuleHit(
                    "R004_BP_ABNORMAL",
                    "MEDIUM",
                    "血压异常：收缩压 " + (bpSys == null ? "-" : plain(bpSys))
                            + " mmHg，舒张压 " + (bpDia == null ? "-" : plain(bpDia)) + " mmHg"
            ));
        }

        JsonNode recoveryFeel = answers == null ? null : answers.get("recoveryFeel");
        JsonNode adherence = answers == null ? null : answers.get("medicationAdherence");
        boolean poorRecovery = recoveryFeel != null && recoveryFeel.isTextual()
                && "poor".equals(recoveryFeel.asText());
        boolean notTakingMedication = adherence != null && adherence.isTextual()
                && "no".equals(adherence.asText());
        if (poorRecovery || notTakingMedication) {
            List<String> reasons = new ArrayList<>();
            if (poorRecovery) {
                reasons.add("整体恢复感受为较差/有加重");
            }
            if (notTakingMedication) {
                reasons.add("未按医嘱服药");
            }
            hits.add(new RuleHit(
                    "R005_POOR_RECOVERY",
                    "MEDIUM",
                    String.join("；", reasons)
            ));
        }

        String priority = hits.stream().anyMatch(hit -> "HIGH".equals(hit.severity()))
                ? "HIGH"
                : (hits.isEmpty() ? "LOW" : "MEDIUM");
        return new RuleEvaluation(priority, !hits.isEmpty(), List.copyOf(hits));
    }

    private BigDecimal number(JsonNode answers, String key) {
        if (answers == null) {
            return null;
        }
        JsonNode value = answers.get(key);
        if (value == null || !value.isNumber()) {
            return null;
        }
        return value.decimalValue();
    }

    private String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
