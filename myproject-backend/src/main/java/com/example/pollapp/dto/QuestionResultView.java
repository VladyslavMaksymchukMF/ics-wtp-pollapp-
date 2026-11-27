package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;

import java.util.ArrayList;
import java.util.List;

/**
 * Aggregated results for one question, shaped for the server-rendered results page. Only the
 * fields relevant to the question's {@link AnswerType} are populated.
 */
public class QuestionResultView {
    private final Long questionId;
    private final String text;
    private final AnswerType type;
    private final long totalResponses;

    private List<OptionCount> options = new ArrayList<>();   // choice questions
    private long yesCount;                                   // boolean
    private long noCount;                                    // boolean
    private Double average;                                  // numeric
    private List<String> textAnswers = new ArrayList<>();    // text

    public QuestionResultView(Long questionId, String text, AnswerType type, long totalResponses) {
        this.questionId = questionId;
        this.text = text;
        this.type = type;
        this.totalResponses = totalResponses;
    }

    public Long getQuestionId() { return questionId; }
    public String getText() { return text; }
    public AnswerType getType() { return type; }
    public long getTotalResponses() { return totalResponses; }
    public List<OptionCount> getOptions() { return options; }
    public long getYesCount() { return yesCount; }
    public long getNoCount() { return noCount; }
    public Double getAverage() { return average; }
    public List<String> getTextAnswers() { return textAnswers; }

    public void setOptions(List<OptionCount> options) { this.options = options; }
    public void setYesCount(long yesCount) { this.yesCount = yesCount; }
    public void setNoCount(long noCount) { this.noCount = noCount; }
    public void setAverage(Double average) { this.average = average; }
    public void setTextAnswers(List<String> textAnswers) { this.textAnswers = textAnswers; }

    // Convenience for the boolean bar in the template
    public int getYesPercent() { return totalResponses == 0 ? 0 : (int) Math.round(yesCount * 100.0 / totalResponses); }
    public int getNoPercent() { return totalResponses == 0 ? 0 : (int) Math.round(noCount * 100.0 / totalResponses); }

    /** Highest vote count among the options (0 if none) — used to flag the leading option(s). */
    public long getLeadingCount() {
        return options.stream().mapToLong(OptionCount::getCount).max().orElse(0L);
    }
}
