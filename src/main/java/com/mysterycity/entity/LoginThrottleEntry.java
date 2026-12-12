package com.mysterycity.entity;

import jakarta.persistence.*;

/**
 * Compteur anti brute-force persisté en base (table login_throttle).
 * Une ligne par clé : "ip:<adresse>" ou "compte:<identifiant>".
 * Le stockage en BDD rend le throttle partagé entre nœuds WildFly
 * (contrairement à une table ConcurrentHashMap locale à chaque instance).
 */
@Entity
@Table(name = "login_throttle",
        uniqueConstraints = @UniqueConstraint(columnNames = "cle"))
public class LoginThrottleEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Clé unique : "ip:1.2.3.4" ou "compte:pseudo" (normalisé minuscules). */
    @Column(nullable = false, length = 200, unique = true)
    private String cle;

    /** Timestamp du début de la fenêtre de comptage (epoch ms). */
    @Column(nullable = false)
    private long debut;

    /** Nombre d'échecs dans la fenêtre courante. */
    @Column(nullable = false)
    private int echecs;

    /** Timestamp jusqu'auquel la clé est bloquée (epoch ms, 0 = pas bloqué). */
    @Column(name = "bloque_jusqu", nullable = false)
    private long bloqueJusqu;

    /** Nombre de paliers de blocage déjà franchis (durée croissante). */
    @Column(nullable = false)
    private int paliers;

    /** Dernière mise à jour (epoch ms) — sert à la purge des lignes mortes. */
    @Column(nullable = false)
    private long maj;

    public LoginThrottleEntry() {}

    public LoginThrottleEntry(String cle, long maintenant) {
        this.cle = cle;
        this.debut = maintenant;
        this.echecs = 0;
        this.bloqueJusqu = 0;
        this.paliers = 0;
        this.maj = maintenant;
    }

    // Getters et Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCle() { return cle; }
    public void setCle(String cle) { this.cle = cle; }
    public long getDebut() { return debut; }
    public void setDebut(long debut) { this.debut = debut; }
    public int getEchecs() { return echecs; }
    public void setEchecs(int echecs) { this.echecs = echecs; }
    public long getBloqueJusqu() { return bloqueJusqu; }
    public void setBloqueJusqu(long bloqueJusqu) { this.bloqueJusqu = bloqueJusqu; }
    public int getPaliers() { return paliers; }
    public void setPaliers(int paliers) { this.paliers = paliers; }
    public long getMaj() { return maj; }
    public void setMaj(long maj) { this.maj = maj; }
}
