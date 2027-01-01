package com.delibera.ecole.service;

import com.delibera.commun.erreur.RegleMetierException;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.apache.batik.transcoder.SVGAbstractTranscoder;
import org.apache.batik.transcoder.TranscoderException;
import org.apache.batik.transcoder.TranscoderInput;
import org.apache.batik.transcoder.TranscoderOutput;
import org.apache.batik.transcoder.image.PNGTranscoder;
import org.w3c.dom.Attr;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * Contrôle d'un logo déposé (décisions 0034 et 0052) : PNG, JPEG ou SVG reconnu à son contenu,
 * 1 Mo au plus, de toutes proportions. Une image PNG ou JPEG est réduite à 512 px au plus grand
 * côté et enregistrée en PNG ; un SVG reste vectoriel. Un SVG est reconstruit à partir d'une liste blanche d'éléments et d'attributs : scripts,
 * attributs {@code on*}, liens, images, styles et ressources externes disparaissent.
 */
final class ControleLogo {

  static final int TAILLE_MAX = 1024 * 1024;
  /** Au-delà, un PNG de 1 Mo pourrait demander des gigaoctets une fois décodé. */
  /** Plus grand côté du logo matriciel enregistré : au-delà, il est réduit (décision 0052). */
  static final int COTE_STOCKE = 512;

  /**
   * Plus grand côté accepté au décodage : un petit fichier pourrait sinon demander des gigaoctets
   * une fois décodé. Au-delà, le logo est refusé ; en deçà, il est réduit à {@link #COTE_STOCKE}.
   */
  static final int COTE_MAX_DECODE = 8192;

  /** Pixels au plus au décodage (même raison que {@link #COTE_MAX_DECODE}). */
  static final long PIXELS_MAX = 40_000_000L;

  private static final byte[] SIGNATURE_JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
  private static final byte[] SIGNATURE_PNG =
      {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
  private static final String NS_SVG = "http://www.w3.org/2000/svg";
  private static final String NS_XLINK = "http://www.w3.org/1999/xlink";

  private static final Set<String> ELEMENTS = Set.of("svg", "g", "defs", "title", "desc",
      "symbol", "use", "path", "rect", "circle", "ellipse", "line", "polyline", "polygon", "text",
      "tspan", "linearGradient", "radialGradient", "stop", "clipPath", "mask", "pattern");

  private static final Set<String> ATTRIBUTS = Set.of("id", "viewBox", "width", "height", "x",
      "y", "x1", "y1", "x2", "y2", "cx", "cy", "r", "rx", "ry", "fx", "fy", "dx", "dy", "d",
      "points", "transform", "fill", "fill-opacity", "fill-rule", "stroke", "stroke-width",
      "stroke-opacity", "stroke-linecap", "stroke-linejoin", "stroke-miterlimit",
      "stroke-dasharray", "stroke-dashoffset", "opacity", "clip-path", "clip-rule",
      "clipPathUnits", "mask", "maskUnits", "maskContentUnits", "offset", "stop-color",
      "stop-opacity", "gradientUnits", "gradientTransform", "spreadMethod", "patternUnits",
      "patternContentUnits", "patternTransform", "preserveAspectRatio", "font-family",
      "font-size", "font-weight", "font-style", "text-anchor", "dominant-baseline",
      "letter-spacing", "display", "visibility", "style", "version");

  /** {@code url(...)} : seule une référence interne ({@code url(#id)}) est gardée. */
  private static final Pattern URL = Pattern.compile("url\\s*\\(([^)]*)\\)",
      Pattern.CASE_INSENSITIVE);
  private static final Pattern INTERDIT = Pattern.compile(
      "javascript:|expression\\s*\\(|@import|behavior\\s*:|-moz-binding", Pattern.CASE_INSENSITIVE);

  private ControleLogo() {}

  /**
   * Contrôle le fichier et renvoie ce qui sera stocké.
   *
   * @throws RegleMetierException {@code LOGO_TROP_VOLUMINEUX}, {@code LOGO_FORMAT_INVALIDE}
   */
  static Logo controler(byte[] contenu) {
    if (contenu == null || contenu.length == 0) {
      throw formatInvalide();
    }
    if (contenu.length > TAILLE_MAX) {
      throw new RegleMetierException("LOGO_TROP_VOLUMINEUX", "Le logo fait 1 Mo au plus.");
    }
    if (estPng(contenu) || estJpeg(contenu)) {
      return new Logo(matricielEnPng(contenu), Logo.PNG);
    }
    byte[] svg = nettoyerSvg(contenu);
    enPng(new Logo(svg, Logo.SVG), 64);
    return new Logo(svg, Logo.SVG);
  }

  /** PNG tenant dans un carré de {@code cote} pixels, proportions gardées. */
  static byte[] enPng(Logo logo, int cote) {
    return enPng(logo, cote, cote);
  }

  /**
   * PNG tenant dans {@code largeurMax} × {@code hauteurMax} pixels, proportions gardées : un PNG
   * plus grand est réduit, un PNG plus petit rendu tel quel, un SVG dessiné à cette taille.
   */
  static byte[] enPng(Logo logo, int largeurMax, int hauteurMax) {
    TailleLogo taille = taille(logo).dans(largeurMax, hauteurMax);
    int largeur = Math.max(1, (int) Math.round(taille.largeur()));
    int hauteur = Math.max(1, (int) Math.round(taille.hauteur()));
    if (Logo.PNG.equals(logo.type())) {
      TailleLogo origine = taille(logo);
      if (origine.largeur() <= largeurMax && origine.hauteur() <= hauteurMax) {
        return logo.contenu();
      }
      try {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(logo.contenu()));
        if (image == null) {
          throw formatInvalide();
        }
        return ecrirePng(redimensionner(image, largeur, hauteur));
      } catch (IOException e) {
        throw formatInvalide();
      }
    }
    PNGTranscoder transcodeur = new PNGTranscoder();
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_WIDTH, (float) largeur);
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_HEIGHT, (float) hauteur);
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_ALLOW_EXTERNAL_RESOURCES, false);
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      transcodeur.transcode(new TranscoderInput(new ByteArrayInputStream(logo.contenu())),
          new TranscoderOutput(sortie));
      return sortie.toByteArray();
    } catch (TranscoderException | IOException | RuntimeException e) {
      throw formatInvalide();
    }
  }

  /** Dimensions intrinsèques : pixels d'un PNG, {@code viewBox} (ou width/height) d'un SVG. */
  static TailleLogo taille(Logo logo) {
    byte[] contenu = logo.contenu();
    if (Logo.PNG.equals(logo.type())) {
      if (!estPng(contenu)) {
        throw formatInvalide();
      }
      ByteBuffer entete = ByteBuffer.wrap(contenu, 16, 8);
      return new TailleLogo(entete.getInt(), entete.getInt());
    }
    try {
      return dimensionsSvg(analyseur().parse(new ByteArrayInputStream(contenu))
          .getDocumentElement());
    } catch (SAXException | IOException e) {
      throw formatInvalide();
    }
  }

  private static boolean estPng(byte[] contenu) {
    return contenu.length >= 24
        && Arrays.equals(contenu, 0, SIGNATURE_PNG.length, SIGNATURE_PNG, 0, SIGNATURE_PNG.length);
  }

  private static boolean estJpeg(byte[] contenu) {
    return contenu.length >= 3 && Arrays.equals(contenu, 0, 3, SIGNATURE_JPEG, 0, 3);
  }

  /**
   * PNG ou JPEG, quelles que soient ses proportions (décision 0052) : les dimensions sont lues
   * avant le décodage, puis l'image est réduite à {@link #COTE_STOCKE} px au plus grand côté et
   * enregistrée en PNG. Un PNG déjà assez petit est gardé tel quel.
   */
  private static byte[] matricielEnPng(byte[] contenu) {
    ImageReader lecteur = null;
    try (ImageInputStream entree = ImageIO.createImageInputStream(
        new ByteArrayInputStream(contenu))) {
      Iterator<ImageReader> lecteurs = ImageIO.getImageReaders(entree);
      if (entree == null || !lecteurs.hasNext()) {
        throw formatInvalide();
      }
      lecteur = lecteurs.next();
      lecteur.setInput(entree, true, true);
      int largeur = lecteur.getWidth(0);
      int hauteur = lecteur.getHeight(0);
      if (largeur <= 0 || hauteur <= 0) {
        throw formatInvalide();
      }
      if (largeur > COTE_MAX_DECODE || hauteur > COTE_MAX_DECODE
          || (long) largeur * hauteur > PIXELS_MAX) {
        throw new RegleMetierException("LOGO_TROP_VOLUMINEUX", "Le logo fait "
            + COTE_MAX_DECODE + " px de côté au plus (" + largeur + " × " + hauteur + " px).");
      }
      BufferedImage image = lecteur.read(0);
      if (image == null) {
        throw formatInvalide();
      }
      int cote = Math.max(largeur, hauteur);
      if (estPng(contenu) && cote <= COTE_STOCKE) {
        return contenu;
      }
      double echelle = Math.min(1.0, (double) COTE_STOCKE / cote);
      return ecrirePng(redimensionner(image,
          Math.max(1, (int) Math.round(largeur * echelle)),
          Math.max(1, (int) Math.round(hauteur * echelle))));
    } catch (RegleMetierException e) {
      throw e;
    } catch (IOException | RuntimeException e) {
      throw formatInvalide();
    } finally {
      if (lecteur != null) {
        lecteur.dispose();
      }
    }
  }

  /**
   * Image à la taille voulue, en réductions successives par moitié puis bicubique : une
   * réduction directe d'un grand facteur crénelle le dessin.
   */
  private static BufferedImage redimensionner(BufferedImage source, int largeur, int hauteur) {
    boolean alpha = source.getColorModel().hasAlpha();
    int type = alpha ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
    BufferedImage courante = source;
    int l = source.getWidth();
    int h = source.getHeight();
    do {
      l = l / 2 >= largeur ? l / 2 : largeur;
      h = h / 2 >= hauteur ? h / 2 : hauteur;
      BufferedImage suivante = new BufferedImage(l, h, type);
      Graphics2D g = suivante.createGraphics();
      try {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
            RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(courante, 0, 0, l, h, null);
      } finally {
        g.dispose();
      }
      courante = suivante;
    } while (l != largeur || h != hauteur);
    return courante;
  }

  private static byte[] ecrirePng(BufferedImage image) throws IOException {
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      if (!ImageIO.write(image, "png", sortie)) {
        throw formatInvalide();
      }
      return sortie.toByteArray();
    }
  }

  private static byte[] nettoyerSvg(byte[] contenu) {
    Document source;
    try {
      source = analyseur().parse(new ByteArrayInputStream(contenu));
    } catch (SAXException | IOException e) {
      throw formatInvalide();
    }
    Element racine = source.getDocumentElement();
    if (!NS_SVG.equals(racine.getNamespaceURI()) || !"svg".equals(racine.getLocalName())) {
      throw formatInvalide();
    }
    dimensionsSvg(racine);
    try {
      Document propre = analyseur().newDocument();
      propre.appendChild(copier(racine, propre));
      Transformer t = transformations().newTransformer();
      t.setOutputProperty(OutputKeys.ENCODING, StandardCharsets.UTF_8.name());
      t.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
      StringWriter sortie = new StringWriter();
      t.transform(new DOMSource(propre), new StreamResult(sortie));
      return sortie.toString().getBytes(StandardCharsets.UTF_8);
    } catch (TransformerException e) {
      throw formatInvalide();
    }
  }

  /**
   * Dimensions d'un SVG, quelles que soient ses proportions (décision 0052) : {@code viewBox},
   * sinon {@code width} et {@code height} absolus. Sans elles, le logo ne peut pas être placé.
   */
  private static TailleLogo dimensionsSvg(Element svg) {
    String viewBox = svg.getAttribute("viewBox").trim();
    if (!viewBox.isEmpty()) {
      String[] v = viewBox.split("[\\s,]+");
      double l = v.length == 4 ? nombre(v[2]) : Double.NaN;
      double h = v.length == 4 ? nombre(v[3]) : Double.NaN;
      if (!(l > 0) || !(h > 0)) {
        throw formatInvalide();
      }
      return new TailleLogo(l, h);
    }
    double l = nombre(svg.getAttribute("width").trim().replaceFirst("px$", ""));
    double h = nombre(svg.getAttribute("height").trim().replaceFirst("px$", ""));
    if (!(l > 0) || !(h > 0)) {
      throw new RegleMetierException("LOGO_FORMAT_INVALIDE",
          "Le logo SVG doit avoir une viewBox, ou une largeur et une hauteur.");
    }
    return new TailleLogo(l, h);
  }

  private static double nombre(String s) {
    try {
      return Double.parseDouble(s);
    } catch (NumberFormatException e) {
      return Double.NaN;
    }
  }

  /** Copie de l'élément et de ses descendants admis ; le reste disparaît. */
  private static Element copier(Element source, Document cible) {
    Element copie = cible.createElementNS(NS_SVG, source.getLocalName());
    NamedNodeMap attributs = source.getAttributes();
    for (int i = 0; i < attributs.getLength(); i++) {
      Attr a = (Attr) attributs.item(i);
      String nom = a.getLocalName() == null ? a.getName() : a.getLocalName();
      String ns = a.getNamespaceURI();
      String valeur = a.getValue();
      if ("href".equals(nom) && (ns == null || NS_XLINK.equals(ns))) {
        if ("use".equals(source.getLocalName()) && valeur.trim().startsWith("#")) {
          copie.setAttributeNS(NS_XLINK, "xlink:href", valeur.trim());
        }
      } else if (ns == null && ATTRIBUTS.contains(nom) && valeurSure(valeur)) {
        copie.setAttribute(nom, valeur);
      }
    }
    for (Node n = source.getFirstChild(); n != null; n = n.getNextSibling()) {
      if (n instanceof Element e) {
        if (NS_SVG.equals(e.getNamespaceURI()) && ELEMENTS.contains(e.getLocalName())
            && !"svg".equals(e.getLocalName()) && !useExterne(e)) {
          copie.appendChild(copier(e, cible));
        }
      } else if (n.getNodeType() == Node.TEXT_NODE
          || n.getNodeType() == Node.CDATA_SECTION_NODE) {
        if (Set.of("text", "tspan", "title", "desc").contains(source.getLocalName())) {
          copie.appendChild(cible.createTextNode(n.getNodeValue()));
        }
      }
    }
    return copie;
  }

  /** {@code <use>} sans référence interne : retiré, sinon le rendu échoue. */
  private static boolean useExterne(Element e) {
    if (!"use".equals(e.getLocalName())) {
      return false;
    }
    String href = e.hasAttributeNS(NS_XLINK, "href") ? e.getAttributeNS(NS_XLINK, "href")
        : e.getAttribute("href");
    return !href.trim().startsWith("#");
  }

  private static boolean valeurSure(String valeur) {
    if (INTERDIT.matcher(valeur).find()) {
      return false;
    }
    Matcher m = URL.matcher(valeur);
    while (m.find()) {
      String cible = m.group(1).trim().replaceAll("^['\"]|['\"]$", "");
      if (!cible.startsWith("#")) {
        return false;
      }
    }
    return !valeur.toLowerCase(Locale.ROOT).contains("data:");
  }

  private static DocumentBuilder analyseur() {
    try {
      DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
      f.setNamespaceAware(true);
      f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
      f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      f.setFeature("http://xml.org/sax/features/external-general-entities", false);
      f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
      f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
      f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
      f.setXIncludeAware(false);
      f.setExpandEntityReferences(false);
      DocumentBuilder b = f.newDocumentBuilder();
      b.setErrorHandler(null);
      return b;
    } catch (ParserConfigurationException e) {
      throw new IllegalStateException(e);
    }
  }

  private static TransformerFactory transformations() {
    TransformerFactory f = TransformerFactory.newInstance();
    f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    f.setAttribute(XMLConstants.ACCESS_EXTERNAL_STYLESHEET, "");
    return f;
  }

  private static RegleMetierException formatInvalide() {
    return new RegleMetierException("LOGO_FORMAT_INVALIDE",
        "Le logo doit être un fichier PNG ou SVG valide.");
  }

}
