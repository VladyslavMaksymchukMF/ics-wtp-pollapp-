package com.example.pollapp.dto;

import com.example.pollapp.model.AnswerType;

import java.util.List;

public class QuestionResultResponse {

    private final Long questionId;
    private final String questionText;
    private final AnswerType answerType;
    private final List<AnswerEntryResponse> answers;

    public QuestionResultResponse(Long questionId, String questionText,
                                  AnswerType answerType, List<AnswerEntryResponse> answers) {
        this.questionId = questionId;
        this.questionText = questionText;
        this.answerType = answerType;
        this.answers = answers;
    }

    public Long getQuestionId() { return questionId; }
    public String getQuestionText() { return questionText; }
    public AnswerType getAnswerType() { return answerType; }
    public List<AnswerEntryResponse> getAnswers() { return answers; }
}