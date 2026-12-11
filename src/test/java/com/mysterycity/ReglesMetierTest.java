package com.mysterycity;

import com.mysterycity.entity.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests unitaires des règles métier : rôles, votes, XP, énigmes Escape Room.
 * Couvre les points critiques sans base de données (entités pures).
 */
public class ReglesMetierTest {

    // ------------------------------------------------------------------
    // Rôles — D.1
    // ------------------------------------------------------------------

    @Test
    public void testRolesSessionPlayer() {
        User hote = new User("hote", "hote@ex.com", "pwd");
        GameSession session = new GameSession(hote, GameSession.GameType.TRAITOR);
        SessionPlayer p = new SessionPlayer(session, hote);

        p.setRole(SessionPlayer.PlayerRole.TRAITOR);
        assertEquals(SessionPlayer.PlayerRole.TRAITOR, p.getRole());
        assertEquals(SessionPlayer.PlayerRole.DETECTIVE, SessionPlayer.PlayerRole.DETECTIVE);
        assertEquals(4, SessionPlayer.PlayerRole.values().length); // + PLAYER (Escape Room)
    }

    // ------------------------------------------------------------------
    // Votes — TB-07 / D.9
    // ------------------------------------------------------------------

    @Test
    public void testVoteTraitorVersCible() {
        User u1 = new User("a", "a@ex.com", "p");
        User u2 = new User("b", "b@ex.com", "p");
        GameSession session = new GameSession(u1, GameSession.GameType.TRAITOR);
        SessionPlayer votant = new SessionPlayer(session, u1);
        SessionPlayer cible = new SessionPlayer(session, u2);
        TraitorRound round = new TraitorRound(session, 1);

        TraitorVote vote = new TraitorVote(round, votant, cible);
        assertEquals(votant, vote.getVoter());
        assertEquals(cible, vote.getTarget());
        assertNotNull(vote.getCastAt());
    }

    @Test
    public void testVotePasserCibleNulle() {
        User u1 = new User("a", "a@ex.com", "p");
        GameSession session = new GameSession(u1, GameSession.GameType.TRAITOR);
        TraitorVote vote = new TraitorVote(new TraitorRound(session, 1),
                new SessionPlayer(session, u1), null);
        assertNull(vote.getTarget()); // "Passer" = pas d'exclusion
    }

    // ------------------------------------------------------------------
    // XP et niveau — D.8
    // ------------------------------------------------------------------

    @Test
    public void testXpLevelFormula() {
        User.XP_PAR_NIVEAU = 100;
        User user = new User("u", "u@ex.com", "p");
        assertEquals(1, user.getLevel());
        user.setTotalXp(100);
        assertTrue(user.addXp(0));           // sqrt(100/100)+1 = 2
        assertEquals(2, user.getLevel());
        user.setTotalXp(400);
        assertTrue(user.addXp(0));           // sqrt(400/100)+1 = 3
        assertEquals(3, user.getLevel());
    }

    @Test
    public void testXpSeuilAdmin() {
        // Le seuil est configurable : 400 XP de base → niveau 2 à 400 XP
        int ancien = User.XP_PAR_NIVEAU;
        try {
            User.XP_PAR_NIVEAU = 400;
            User user = new User("u2", "u2@ex.com", "p");
            user.setTotalXp(400);
            assertTrue(user.addXp(0));
            assertEquals(2, user.getLevel());
        } finally {
            User.XP_PAR_NIVEAU = ancien; // restaure pour les autres tests
        }
    }

    // ------------------------------------------------------------------
    // Escape Room — BK-12/13
    // ------------------------------------------------------------------

    @Test
    public void testEnigmeCheckSolution() {
        User hote = new User("h", "h@ex.com", "p");
        GameSession session = new GameSession(hote, GameSession.GameType.ESCAPE_ROOM);
        EscapePuzzle puzzle = new EscapePuzzle(session, "Code", 1);
        puzzle.setSolution("ROUGE");

        assertTrue(puzzle.checkSolution("rouge"));  // insensible à la casse
        assertTrue(puzzle.checkSolution("ROUGE"));
        assertFalse(puzzle.checkSolution("bleu"));
        assertFalse(puzzle.checkSolution(null));
    }

    @Test
    public void testEnigmeCycleDeVie() {
        User hote = new User("h", "h@ex.com", "p");
        GameSession session = new GameSession(hote, GameSession.GameType.ESCAPE_ROOM);
        EscapePuzzle puzzle = new EscapePuzzle(session, "Enigme", 1);

        assertEquals(EscapePuzzle.PuzzleStatus.LOCKED, puzzle.getStatus());
        puzzle.start();
        assertEquals(EscapePuzzle.PuzzleStatus.IN_PROGRESS, puzzle.getStatus());
        assertNotNull(puzzle.getStartedAt());
        puzzle.solve();
        assertEquals(EscapePuzzle.PuzzleStatus.SOLVED, puzzle.getStatus());
        assertNotNull(puzzle.getSolvedAt());
    }

    @Test
    public void testIndiceReveal() {
        User hote = new User("h", "h@ex.com", "p");
        GameSession session = new GameSession(hote, GameSession.GameType.ESCAPE_ROOM);
        EscapePuzzle puzzle = new EscapePuzzle(session, "Enigme", 1);
        EscapeClue indice = new EscapeClue(puzzle, hote, "indice secret");

        assertFalse(indice.getIsRevealed());
        assertNull(indice.getRevealedAt());
        indice.reveal();
        assertTrue(indice.getIsRevealed());
        assertNotNull(indice.getRevealedAt());
        indice.hide();
        assertFalse(indice.getIsRevealed());
        assertNull(indice.getRevealedAt());
    }

    // ------------------------------------------------------------------
    // Session — lobby et annulation (D.9)
    // ------------------------------------------------------------------

    @Test
    public void testSessionCancelEtFull() {
        User hote = new User("h", "h@ex.com", "p");
        GameSession session = new GameSession(hote, GameSession.GameType.TRAITOR);
        session.setMaxPlayers(2);
        session.setMinPlayers(2);

        assertFalse(session.isFull());
        session.getPlayers().add(new SessionPlayer(session, hote));
        assertFalse(session.isFull()); // 1/2
        session.getPlayers().add(new SessionPlayer(session,
                new User("j", "j@ex.com", "p")));
        assertTrue(session.isFull());  // 2/2

        session.cancel();
        assertTrue(session.isCancelled());
    }

    @Test
    public void testStatutsJoueur() {
        // Les statuts possibles : ALIVE, EXCLUDED, LEFT, REPLACED_BY_BOT
        assertEquals(4, SessionPlayer.PlayerStatus.values().length);
        assertEquals("ALIVE", SessionPlayer.PlayerStatus.ALIVE.name());
        assertEquals("EXCLUDED", SessionPlayer.PlayerStatus.EXCLUDED.name());
        assertEquals("LEFT", SessionPlayer.PlayerStatus.LEFT.name());
        assertEquals("REPLACED_BY_BOT", SessionPlayer.PlayerStatus.REPLACED_BY_BOT.name());
    }
}
