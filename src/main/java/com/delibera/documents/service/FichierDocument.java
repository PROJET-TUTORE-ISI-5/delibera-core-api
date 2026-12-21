package com.delibera.documents.service;

/** Fichier d'un document à télécharger. */
public record FichierDocument(String nom, String typeMime, byte[] contenu) {}
