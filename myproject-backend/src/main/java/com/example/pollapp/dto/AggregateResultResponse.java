package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;

public class AggregateResultResponse {

    private final Long questionId;
    private final String questionText;
    private final AnswerType answerType;
    private final Long countYes;
    private final Long countNo;
    private final Double average;

    public AggregateResultResponse(Long questionId, String questionText, AnswerType answerType,
                                   Long countYes, Long countNo, Double average) {
        this.questionId = questionId;
        this.questionText = questionText;
        this.answerType = answerType;
        this.countYes = countYes;
        this.countNo = countNo;
        this.average = average;
    }

    public Long getQuestionId() { return questionId; }
    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public Long getCountYes() { return countYes; }
    public Long getCountNo() { return countNo; }
    public Double getAverage() { return average; }
}
