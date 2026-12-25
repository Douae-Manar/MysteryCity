package com.mysterycity.dto;

/**
 * DTO pour la soumission d'une énigme.
 * La réponse correcte est lue en base — jamais fournie par le client.
 */
public class EnigmeSubmission {
    private Long attemptId;
    private Long questionId;
    private String answer;

    public Long getAttemptId() { return attemptId; }
    public void setAttemptId(Long attemptId) { this.attemptId = attemptId; }
    public Long getQuestionId() { return questionId; }
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    public String getAnswer() { return answer; }
    public void setAnswer(String answer) { this.answer = answer; }
}
