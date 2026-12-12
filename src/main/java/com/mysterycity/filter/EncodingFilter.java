package com.mysterycity.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;

import java.io.IOException;

/**
 * ============================================================================
 * EncodingFilter — Force l'UTF-8 sur toutes les requêtes/réponses.
 * ============================================================================
 * Référence cahier des charges §12 (Filtres — EncodingFilter) :
 *   « Force l'UTF-8 pour les accents des questions et des pseudos. »
 *
 * Ce filtre DOIT s'exécuter AVANT la lecture des paramètres par les Servlets,
 * sinon les caractères accentués (é, è, à...) seraient mal interprétés
 * (default ISO-8859-1 sur certains serveurs).
 *
 * On positionne request.setCharacterEncoding("UTF-8") AVANT chain.doFilter.
 * ============================================================================
 */
// Le mapping /* est déclaré dans web.xml (ordre garanti : Encoding -> Auth -> Admin).
// On ne met PAS urlPatterns ici pour éviter un double mapping avec web.xml.
@WebFilter(filterName = "EncodingFilter")
public class EncodingFilter implements Filter {

    private static final String ENCODING = "UTF-8";

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Rien à initialiser
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {

        // Force l'encodage des paramètres de la requête (avant lecture !)
        if (req.getCharacterEncoding() == null) {
            req.setCharacterEncoding(ENCODING);
        }
        // Force l'encodage de la réponse (HTML renvoyé au navigateur)
        resp.setCharacterEncoding(ENCODING);

        chain.doFilter(req, resp);
    }

    @Override
    public void destroy() { }
}
