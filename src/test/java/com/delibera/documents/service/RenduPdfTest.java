package com.delibera.documents.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.delibera.calcul.domaine.EtatDecision;
import com.delibera.deliberation.service.DonneesPV;
import com.delibera.ecole.service.InfosEcole;
import com.delibera.ecole.service.Logo;
import com.delibera.securite.domaine.QualiteJury;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** Mise en page du PV par défaut (décision 0025), sur des données fictives. */
class RenduPdfTest {

  private final RenduPdf rendu = new RenduPdf();

  @Test
  void lePvContientLeJuryLesMotifsEtLEmpreinteDuContenu() throws Exception {
    DonneesPV donnees = donnees(3);
    String empreinte = Empreintes.contenu(donnees);

    byte[] pdf = rendu.pdf("pv", variables(donnees, empreinte, false));

    String texte = texte(pdf);
    assertThat(texte).contains("Procès-verbal de délibération", "SJI-PV-2026-0042",
        "Paul Exemple", "Président", "Mia Exemple", "ETU-0001", "Admis après rattrapage *",
        "Assiduité et progression constatées", "EC-PROG1", "9,50", "10,00",
        "CREDITS_ANNUELS >= 60 (seuil limite 54)", "20/07/2027 à 16h30",
        "Empreinte du contenu",
        new FormatsDocument(ZoneId.of("Africa/Douala")).abrege(empreinte));
    assertThat(texte).doesNotContain("PROJET");
  }

  @Test
  void unProjetLeSignaleEtLEmpreinteDuContenuIgnoreLaPublication() throws Exception {
    DonneesPV donnees = donnees(2);
    DonneesPV publie = new DonneesPV(donnees.deliberationId(), donnees.annee(),
        donnees.niveau(), donnees.niveauLibelle(), donnees.cycle(), donnees.dateSeance(),
        donnees.dateCloture(), LocalDate.of(2027, 7, 25), donnees.parametresVersion(),
        donnees.regles(), donnees.jury(), donnees.synthese(), donnees.resultats(),
        donnees.decisions(), donnees.relevements(), donnees.reouvertures());

    assertThat(Empreintes.contenu(publie)).isEqualTo(Empreintes.contenu(donnees))
        .hasSize(64);
    assertThat(texte(rendu.pdf("pv", variables(donnees, Empreintes.contenu(donnees), true))))
        .contains("PROJET");
  }

  @Test
  void lePvDe500EtudiantsSeGenereEnMoinsDe5Secondes() {
    DonneesPV donnees = donnees(500);
    rendu.pdf("pv", variables(donnees(5), "0".repeat(64), false));

    long debut = System.nanoTime();
    byte[] pdf = rendu.pdf("pv", variables(donnees, Empreintes.contenu(donnees), false));
    long millis = (System.nanoTime() - debut) / 1_000_000;

    assertThat(pdf.length).isPositive();
    assertThat(millis).as("BNF06 : génération en moins de 5 s").isLessThan(5000);
  }

  @Test
  void leLogoDeLEcoleRemplaceLeSigleEnTete() throws Exception {
    DonneesPV donnees = donnees(2);
    Map<String, Object> sansLogo = variables(donnees, Empreintes.contenu(donnees), false);
    Map<String, Object> avecPng = new HashMap<>(sansLogo);
    java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(32, 32,
        java.awt.image.BufferedImage.TYPE_INT_RGB), "png", png);
    avecPng.put("logoEcole", new Logo(png.toByteArray(), Logo.PNG).adresseData());
    Map<String, Object> avecSvg = new HashMap<>(sansLogo);
    avecSvg.put("logoEcole", new Logo(("<svg xmlns=\"http://www.w3.org/2000/svg\" "
        + "viewBox=\"0 0 10 10\"><rect width=\"10\" height=\"10\" fill=\"#2f5ae5\"/></svg>")
        .getBytes(java.nio.charset.StandardCharsets.UTF_8), Logo.SVG).adresseData());

    assertThat(images(rendu.pdf("pv", sansLogo))).isZero();
    assertThat(images(rendu.pdf("pv", avecPng))).isPositive();
    // Le SVG est dessiné en vectoriel par Batik : le document se génère et diffère
    byte[] svg = rendu.pdf("pv", avecSvg);
    assertThat(texte(svg)).contains("Procès-verbal de délibération");
    assertThat(rendu.html("pv", avecSvg)).contains("data:image/svg+xml;base64,")
        .doesNotContain("class=\"sigle\"");
  }

  @Test
  void unLogoLargeEstDessineSansDeformationDansSonCadre() throws Exception {
    // Logo 400 × 100 : cadre 40 × 14 mm, donc 40 × 10 mm (décision 0052)
    DonneesPV donnees = donnees(2);
    Map<String, Object> v = variables(donnees, Empreintes.contenu(donnees), false);
    java.io.ByteArrayOutputStream png = new java.io.ByteArrayOutputStream();
    javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(400, 100,
        java.awt.image.BufferedImage.TYPE_INT_RGB), "png", png);
    Logo logo = new Logo(png.toByteArray(), Logo.PNG);
    var taille = logo.taille().dans(40, 14);
    v.put("logoEcole", logo.adresseData());
    v.put("logoStyle", String.format(java.util.Locale.ROOT, "width: %.2fmm; height: %.2fmm;",
        taille.largeur(), taille.hauteur()));

    float[] dessin = tailleImage(rendu.pdf("pv", v));

    double pointsParMm = 72 / 25.4;
    assertThat(dessin[0] / pointsParMm).isCloseTo(40, org.assertj.core.data.Offset.offset(0.5));
    assertThat(dessin[1] / pointsParMm).isCloseTo(10, org.assertj.core.data.Offset.offset(0.5));
  }

  /** Largeur et hauteur, en points, de la première image dessinée sur la page 1. */
  private static float[] tailleImage(byte[] pdf) throws Exception {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      float[] taille = new float[2];
      var moteur = new org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine(
          document.getPage(0)) {
        @Override
        public void drawImage(org.apache.pdfbox.pdmodel.graphics.image.PDImage image) {
          if (taille[0] == 0) {
            var m = getGraphicsState().getCurrentTransformationMatrix();
            taille[0] = m.getScalingFactorX();
            taille[1] = m.getScalingFactorY();
          }
        }

        @Override public void appendRectangle(java.awt.geom.Point2D p0, java.awt.geom.Point2D p1,
            java.awt.geom.Point2D p2, java.awt.geom.Point2D p3) {}
        @Override public void clip(int regle) {}
        @Override public void moveTo(float x, float y) {}
        @Override public void lineTo(float x, float y) {}
        @Override public void curveTo(float x1, float y1, float x2, float y2, float x3,
            float y3) {}
        @Override public java.awt.geom.Point2D getCurrentPoint() {
          return new java.awt.geom.Point2D.Float();
        }
        @Override public void closePath() {}
        @Override public void endPath() {}
        @Override public void strokePath() {}
        @Override public void fillPath(int regle) {}
        @Override public void fillAndStrokePath(int regle) {}
        @Override public void shadingFill(org.apache.pdfbox.cos.COSName nom) {}
      };
      moteur.processPage(document.getPage(0));
      return taille;
    }
  }

  private static int images(byte[] pdf) throws Exception {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      int n = 0;
      for (var nom : document.getPage(0).getResources().getXObjectNames()) {
        if (document.getPage(0).getResources().getXObject(nom)
            instanceof org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject) {
          n++;
        }
      }
      return n;
    }
  }

  @Test
  void leModeleDeLEcoleEstPrisSIlExiste() {
    assertThat(RenduPdf.modele("pv", "SJI")).isEqualTo("pv");
    assertThat(RenduPdf.modele("pv", "../x")).isEqualTo("pv");
  }

  private static Map<String, Object> variables(DonneesPV d, String empreinte, boolean projet) {
    Map<String, Object> v = new HashMap<>();
    v.put("d", d);
    v.put("ecole", new InfosEcole(1L, "Institut Exemple", "SJI", "Africa/Douala", true, false));
    v.put("numero", "SJI-PV-2026-0042");
    v.put("version", 2);
    v.put("projet", projet);
    v.put("dateGeneration", LocalDateTime.of(2027, 7, 20, 15, 30));
    v.put("empreinte", empreinte);
    v.put("f", new FormatsDocument(ZoneId.of("Africa/Douala")));
    v.put("libelles", DocumentServiceImpl.LIBELLES);
    return v;
  }

  private static DonneesPV donnees(int effectif) {
    List<DonneesPV.Resultat> resultats = new ArrayList<>();
    Map<EtatDecision, Integer> synthese = new EnumMap<>(EtatDecision.class);
    IntStream.rangeClosed(1, effectif).forEach(i -> {
      EtatDecision etat = i == 1 ? EtatDecision.ADMIS_APRES_RATTRAPAGE : EtatDecision.ADMIS;
      synthese.merge(etat, 1, Integer::sum);
      resultats.add(new DonneesPV.Resultat("ETU-%04d".formatted(i), "Exemple", "Étudiant " + i,
          "T1", 60, 60, 0, new BigDecimal("12.50"), EtatDecision.ADMIS, etat, i == 1, 1));
    });
    return new DonneesPV(7L, "2026-2027", "ING1", "Ingénieur 1", "Cycle ingénieur",
        LocalDateTime.of(2027, 7, 20, 7, 0), LocalDateTime.of(2027, 7, 20, 15, 30), null, 3,
        List.of(new DonneesPV.Regle("ING1-T1", 2, "Passage ING1", "T1", null,
            List.of("CREDITS_ANNUELS >= 60 (seuil limite 54)"))),
        List.of(new DonneesPV.Membre("Paul Exemple", QualiteJury.PRESIDENT),
            new DonneesPV.Membre("Mia Exemple", QualiteJury.MEMBRE)),
        synthese, resultats,
        List.of(new DonneesPV.Decision("ETU-0001", "Exemple", "Étudiant 1", EtatDecision.ADMIS,
            EtatDecision.ADMIS_APRES_RATTRAPAGE, "Assiduité et progression constatées",
            List.of(), "Paul Exemple", LocalDateTime.of(2027, 7, 20, 9, 0))),
        List.of(new DonneesPV.Relevement("ETU-0001", "Exemple", "Étudiant 1", "EC-PROG1",
            new BigDecimal("9.5"), BigDecimal.TEN, "Erreur de report", "Paul Exemple",
            LocalDateTime.of(2027, 7, 20, 8, 0))),
        List.of());
  }

  private static String texte(byte[] pdf) throws Exception {
    try (PDDocument document = Loader.loadPDF(pdf)) {
      return new PDFTextStripper().getText(document).replaceAll("\\s+", " ");
    }
  }
}
