package com.mysterycity;

import com.mysterycity.entity.User;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.GameSession;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires pour les entités du backend Mystery City.
 */
public class EntityTest {

    @Test
    public void testUserCreation() {
        User user = new User("testuser", "test@example.com", "password123");
        assertNotNull(user);
        assertEquals("testuser", user.getUsername());
        assertEquals("test@example.com", user.getEmail());
        assertEquals(User.UserRole.USER, user.getRole());
        assertEquals(0, user.getTotalXp());
        assertEquals(1, user.getLevel());
    }

    @Test
    public void testUserAddXp() {
        User user = new User("testuser", "test@example.com", "password123");
        boolean leveledUp = user.addXp(50);
        assertEquals(50, user.getTotalXp());
        // Avec 50 XP, le niveau ne devrait pas augmenter (besoin de plus d'XP)
        assertFalse(leveledUp);
    }

    @Test
    public void testUserAddXpLevelUp() {
        User user = new User("testuser", "test@example.com", "password123");
        // Ajouter beaucoup d'XP pour faire monter de niveau
        user.setTotalXp(200);
        boolean leveledUp = user.addXp(50);
        assertEquals(250, user.getTotalXp());
        assertTrue(leveledUp);
    }

    @Test
    public void testQuestionCreation() {
        Question question = new Question();
        question.setQuestionText("Quelle est la capitale de la France?");
        question.setCategory(Question.QuestionCategory.CULTURE);
        question.setDifficulty(Question.Difficulty.EASY);
        question.setOptionA("Paris");
        question.setOptionB("Londres");
        question.setOptionC("Berlin");
        question.setOptionD("Madrid");
        question.setCorrectAnswer("A");
        
        assertEquals("Quelle est la capitale de la France?", question.getQuestionText());
        assertEquals(Question.QuestionCategory.CULTURE, question.getCategory());
        assertEquals(Question.Difficulty.EASY, question.getDifficulty());
        assertEquals("Paris", question.getOptionA());
        assertTrue(question.isCorrectAnswer("A"));
        assertFalse(question.isCorrectAnswer("B"));
    }

    @Test
    public void testQuestionGetOptionText() {
        Question question = new Question();
        question.setOptionA("Option A");
        question.setOptionB("Option B");
        question.setOptionC("Option C");
        question.setOptionD("Option D");
        
        assertEquals("Option A", question.getOptionText("A"));
        assertEquals("Option B", question.getOptionText("B"));
        assertEquals("Option C", question.getOptionText("C"));
        assertEquals("Option D", question.getOptionText("D"));
        assertNull(question.getOptionText("E"));
    }

    @Test
    public void testGameSessionCreation() {
        User creator = new User("creator", "creator@example.com", "password");
        GameSession session = new GameSession(creator, GameSession.GameType.QUIZ, GameSession.GameMode.SOLO);
        
        assertEquals(GameSession.GameType.QUIZ, session.getGameType());
        assertEquals(GameSession.GameMode.SOLO, session.getGameMode());
        assertEquals(GameSession.SessionStatus.WAITING, session.getStatus());
        assertTrue(session.getSessionCode() != null && session.getSessionCode().length() == 6);
    }

    @Test
    public void testGameSessionStart() {
        User creator = new User("creator", "creator@example.com", "password");
        GameSession session = new GameSession(creator, GameSession.GameType.QUIZ, GameSession.GameMode.SOLO);
        
        session.start();
        assertEquals(GameSession.SessionStatus.IN_PROGRESS, session.getStatus());
        assertEquals(1, session.getCurrentRound());
    }

    @Test
    public void testGameSessionComplete() {
        User creator = new User("creator", "creator@example.com", "password");
        GameSession session = new GameSession(creator, GameSession.GameType.QUIZ, GameSession.GameMode.SOLO);
        
        session.start();
        session.complete();
        assertEquals(GameSession.SessionStatus.COMPLETED, session.getStatus());
    }

    @Test
    public void testGameSessionCanStart() {
        User creator = new User("creator", "creator@example.com", "password");
        GameSession session = new GameSession(creator, GameSession.GameType.QUIZ, GameSession.GameMode.SOLO);
        
        // Pour le mode SOLO, canStart retourne false car aucun joueur n'est encore ajouté
        // Le créateur doit être ajouté comme joueur pour démarrer
        assertFalse(session.canStart());
    }

    @Test
    public void testQuestionCategoryEnum() {
        assertEquals(4, Question.QuestionCategory.values().length);
        assertEquals("PROGRAMMATION", Question.QuestionCategory.PROGRAMMATION.name());
        assertEquals("CULTURE", Question.QuestionCategory.CULTURE.name());
        assertEquals("PAYS_DRAPEAUX", Question.QuestionCategory.PAYS_DRAPEAUX.name());
        assertEquals("SCIENCES", Question.QuestionCategory.SCIENCES.name());
    }

    @Test
    public void testGameModeEnum() {
        assertEquals(3, GameSession.GameMode.values().length);
        assertEquals("SOLO", GameSession.GameMode.SOLO.name());
        assertEquals("COLLECTIF", GameSession.GameMode.COLLECTIF.name());
        assertEquals("IA", GameSession.GameMode.IA.name());
    }

    @Test
    public void testGameTypeEnum() {
        assertEquals(5, GameSession.GameType.values().length);
        assertEquals("QUIZ", GameSession.GameType.QUIZ.name());
        assertEquals("MEMORY", GameSession.GameType.MEMORY.name());
        assertEquals("ENIGME", GameSession.GameType.ENIGME.name());
        assertEquals("TRAITOR", GameSession.GameType.TRAITOR.name());
        assertEquals("ESCAPE_ROOM", GameSession.GameType.ESCAPE_ROOM.name());
    }
}
