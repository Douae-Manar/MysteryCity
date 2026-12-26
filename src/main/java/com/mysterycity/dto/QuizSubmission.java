package com.mysterycity.dto;

import java.util.List;

// Soumission quiz
public class QuizSubmission {

    private List<Answer> answers;

    // Retourne réponses
    public List<Answer> getAnswers() { return answers; }
    // Définit réponses
    public void setAnswers(List<Answer> answers) { this.answers = answers; }

    public static class Answer {
        private Long questionId;
        private String answer;

        // Retourne question ID
        public Long getQuestionId() { return questionId; }
        // Définit question ID
        public void setQuestionId(Long questionId) { this.questionId = questionId; }
        // Retourne réponse
        public String getAnswer() { return answer; }
        // Définit réponse
        public void setAnswer(String answer) { this.answer = answer; }
    }
}
