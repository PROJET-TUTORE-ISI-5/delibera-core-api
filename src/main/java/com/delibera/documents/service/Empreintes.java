package com.delibera.documents.service;

import com.delibera.deliberation.service.DonneesPV;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Empreintes SHA-256 des PV (décision 0025) : celle du fichier, et celle du contenu, calculée sur
 * les données du PV sous une forme canonique (JSON, champs dans l'ordre des {@code record}). La
 * date de publication n'en fait pas partie : publier ne change pas le PV.
 */
final class Empreintes {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private Empreintes() {}

  static String contenu(DonneesPV donnees) {
    ObjectNode arbre = JSON.valueToTree(donnees);
    arbre.remove("datePublication");
    return sha256(JSON.writeValueAsBytes(arbre));
  }

  static String sha256(byte[] octets) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
