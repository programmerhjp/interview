package com.followup.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PlaceholderAsyncAiDispatcher implements AsyncAiDispatcher {

    private static final Logger log = LoggerFactory.getLogger(PlaceholderAsyncAiDispatcher.class);

    @Override
    public void dispatch(Long submissionId) {
        log.info("Day1 AI dispatcher placeholder: submissionId={} (real AI is Day3 scope)", submissionId);
    }
}
