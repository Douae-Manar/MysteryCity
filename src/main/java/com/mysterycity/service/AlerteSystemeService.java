package com.mysterycity.service;

import com.mysterycity.dao.ParametreJeuDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
public class AlerteSystemeService {

    private static final Logger LOG = Logger.getLogger(AlerteSystemeService.class.getName());
    private static final int SEUIL_ERREURS = 3;

    @Inject
    private NotificationService notificationService;

    @Inject
    private UserDAO userDAO;

    @Inject
    private ParametreJeuDAO parametreJeuDAO;

    private final Map<String, AtomicInteger> compteurs = new ConcurrentHashMap<>();

    // Signale une erreur
    public void signalerErreur(String type, String detail) {
        try {
            int occurrences = compteurs
                    .computeIfAbsent(type, k -> new AtomicInteger())
                    .incrementAndGet();
            if (occurrences < SEUIL_ERREURS) return;

            long aujourdhui = LocalDate.now().toEpochDay();
            String cle = "alerte_sys_" + type;
            if (parametreJeuDAO.getLong(cle, -1) == aujourdhui) return;
            parametreJeuDAO.definir(cle, aujourdhui);

            String titre = "Problème détecté — " + type;
            String message = detail + " (" + occurrences
                    + " occurrences depuis le démarrage).";
            for (User u : userDAO.findAll()) {
                if (u.getRole() == User.UserRole.ADMIN
                        && Boolean.TRUE.equals(u.getActive())) {
                    notificationService.notifySystem(u, titre, message, "/admin");
                }
            }
            LOG.log(Level.WARNING, "Alerte admin envoyée : {0} — {1}",
                    new Object[]{type, detail});
        } catch (Exception e) {
            LOG.log(Level.FINE, "Alerte système impossible", e);
        }
    }
}
