package com.mysterycity.dto;

// Soumission énigme
public class EnigmeSubmission {
    private Long attemptId;
    private Long questionId;
    private String answer;

    // Retourne tentative ID
    public Long getAttemptId() { return attemptId; }
    // Définit tentative ID
    public void setAttemptId(Long attemptId) { this.attemptId = attemptId; }
    // Retourne question ID
    public Long getQuestionId() { return questionId; }
    // Définit question ID
    public void setQuestionId(Long questionId) { this.questionId = questionId; }
    // Retourne réponse
    public String getAnswer() { return answer; }
    // Définit réponse
    public void setAnswer(String answer) { this.answer = answer; }
}
