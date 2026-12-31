package com.followup.rule;

import java.util.List;

public record RuleEvaluation(String priority, boolean needsFollowup, List<RuleHit> hits) {
}
