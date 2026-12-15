package com.inflationshield.workrequest;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Portfolio;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/** A question from an investor to the advisory organization. The answer is the resolution note. */
@Entity
@DiscriminatorValue("ADVISORY")
public class AdvisoryRequest extends WorkRequest {

    protected AdvisoryRequest() {
        // for JPA
    }

    public AdvisoryRequest(UserAccount investor, Portfolio portfolio, String question, LocalDateTime createdAt) {
        super(WorkRequestType.ADVISORY, investor, portfolio, requireQuestion(question), createdAt);
    }

    private static String requireQuestion(String question) {
        if (question == null || question.isBlank()) {
            throw new IllegalArgumentException("Question is required");
        }
        if (question.length() > 1000) {
            throw new IllegalArgumentException("Question must be at most 1000 characters");
        }
        return question.trim();
    }

    @Override
    public String summary() {
        String q = getMessage();
        return "Question: " + (q.length() > 80 ? q.substring(0, 77) + "..." : q);
    }

    @Override
    public Map<String, String> details() {
        Map<String, String> d = new LinkedHashMap<>();
        d.put("question", getMessage());
        if (getResolutionNote() != null) {
            d.put("answer", getResolutionNote());
        }
        return d;
    }
}
