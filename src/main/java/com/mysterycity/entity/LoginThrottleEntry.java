package com.mysterycity.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "login_throttle",
        uniqueConstraints = @UniqueConstraint(columnNames = "cle"))
public class LoginThrottleEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200, unique = true)
    private String cle;

    @Column(nullable = false)
    private long debut;

    @Column(nullable = false)
    private int echecs;

    @Column(name = "bloque_jusqu", nullable = false)
    private long bloqueJusqu;

    @Column(nullable = false)
    private int paliers;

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
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne cle
    public String getCle() { return cle; }
    // Définit cle
    public void setCle(String cle) { this.cle = cle; }
    // Retourne début
    public long getDebut() { return debut; }
    // Définit début
    public void setDebut(long debut) { this.debut = debut; }
    // Retourne échecs
    public int getEchecs() { return echecs; }
    // Définit échecs
    public void setEchecs(int echecs) { this.echecs = echecs; }
    // Retourne bloque jusqu
    public long getBloqueJusqu() { return bloqueJusqu; }
    // Définit bloque jusqu
    public void setBloqueJusqu(long bloqueJusqu) { this.bloqueJusqu = bloqueJusqu; }
    // Retourne paliers
    public int getPaliers() { return paliers; }
    // Définit paliers
    public void setPaliers(int paliers) { this.paliers = paliers; }
    // Retourne maj
    public long getMaj() { return maj; }
    // Définit maj
    public void setMaj(long maj) { this.maj = maj; }
}

