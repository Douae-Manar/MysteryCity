package com.mysterycity;

import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.SessionPlayerDAO;
import com.mysterycity.dao.TraitorRoundDAO;
import com.mysterycity.dao.TraitorVoteDAO;
import com.mysterycity.entity.*;
import com.mysterycity.service.JeuTraitreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires des règles de vote du Traître (TB-07 / D.1, D.9).
 * Les DAO sont mockés : on vérifie les règles métier sans base de données.
 */
public class JeuTraitreVoteTest {

    @Mock private GameSessionDAO gameSessionDAO;
    @Mock private SessionPlayerDAO sessionPlayerDAO;
    @Mock private TraitorRoundDAO traitorRoundDAO;
    @Mock private TraitorVoteDAO traitorVoteDAO;

    @InjectMocks
    private JeuTraitreService service;

    private GameSession session;
    private SessionPlayer votant;
    private SessionPlayer cible;
    private TraitorRound round;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        User hote = new User("hote", "hote@ex.com", "pwd");
        session = new GameSession(hote, GameSession.GameType.TRAITOR);
        session.setId(1L);
        session.setStatus(GameSession.SessionStatus.RUNNING);

        votant = new SessionPlayer(session, hote);
        votant.setId(10L);
        votant.setRole(SessionPlayer.PlayerRole.CITIZEN);

        User autre = new User("autre", "autre@ex.com", "pwd");
        cible = new SessionPlayer(session, autre);
        cible.setId(20L);
        cible.setRole(SessionPlayer.PlayerRole.CITIZEN);

        round = new TraitorRound(session, 1);
        round.setId(5L);
        round.setStatus(TraitorRound.RoundStatus.VOTING);

        when(gameSessionDAO.findById(1L)).thenReturn(Optional.of(session));
        when(traitorRoundDAO.findBySession(1L)).thenReturn(List.of(round));
        when(sessionPlayerDAO.findById(10L)).thenReturn(Optional.of(votant));
        when(sessionPlayerDAO.findById(20L)).thenReturn(Optional.of(cible));
        when(traitorVoteDAO.findByRoundAndVoter(anyLong(), anyLong()))
                .thenReturn(Optional.empty());
        when(traitorVoteDAO.create(any(TraitorVote.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void voteValideEnregistre() {
        TraitorVote vote = service.voter(1L, 10L, 20L);
        assertNotNull(vote);
        assertEquals(cible, vote.getTarget());
        verify(traitorVoteDAO).create(any(TraitorVote.class));
    }

    @Test
    void votePasserCibleNulle() {
        TraitorVote vote = service.voter(1L, 10L, null);
        assertNull(vote.getTarget()); // "Passer" = abstention
    }

    @Test
    void autoVoteRefuse() {
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 10L));
        assertEquals("forbidden_action", ex.getMessage());
    }

    @Test
    void voteSurJoueurExcluRefuse() {
        cible.setStatus(SessionPlayer.PlayerStatus.EXCLUDED);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 20L));
        assertEquals("forbidden_action", ex.getMessage());
    }

    @Test
    void traitreNeVotePasPourTraitre() {
        votant.setRole(SessionPlayer.PlayerRole.TRAITOR);
        cible.setRole(SessionPlayer.PlayerRole.TRAITOR);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 20L));
        assertEquals("forbidden_action", ex.getMessage());
    }

    @Test
    void voteRemplaceLePrecedent() {
        TraitorVote existant = new TraitorVote(round, votant, null);
        existant.setId(99L);
        when(traitorVoteDAO.findByRoundAndVoter(5L, 10L))
                .thenReturn(Optional.of(existant));
        when(traitorVoteDAO.update(any(TraitorVote.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        TraitorVote vote = service.voter(1L, 10L, 20L);
        assertEquals(99L, vote.getId());
        assertEquals(cible, vote.getTarget()); // la cible est remplacée
        verify(traitorVoteDAO).update(any(TraitorVote.class));
        verify(traitorVoteDAO, never()).create(any(TraitorVote.class));
    }

    @Test
    void voteHorsPhaseVoteRefuse() {
        round.setStatus(TraitorRound.RoundStatus.DISCUSSION);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 20L));
        assertEquals("invalid_phase", ex.getMessage());
    }

    @Test
    void voteSurSessionNonRunningRefuse() {
        session.setStatus(GameSession.SessionStatus.LOBBY);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 20L));
        assertEquals("invalid_phase", ex.getMessage());
    }

    @Test
    void voteParJoueurExcluRefuse() {
        votant.setStatus(SessionPlayer.PlayerStatus.EXCLUDED);
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> service.voter(1L, 10L, 20L));
        assertEquals("forbidden_action", ex.getMessage());
    }
}
