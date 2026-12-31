package com.followup.rule;

import com.fasterxml.jackson.databind.JsonNode;

public interface RuleEvaluator {

    RuleEvaluation evaluate(JsonNode answers);
}
