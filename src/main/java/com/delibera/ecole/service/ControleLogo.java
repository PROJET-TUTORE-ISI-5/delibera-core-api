package com.delibera.ecole.service;

import com.delibera.commun.erreur.RegleMetierException;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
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
 * Contrôle d'un logo déposé (décision 0034) : PNG ou SVG reconnu à son contenu, 1 Mo au plus,
 * carré. Un SVG est reconstruit à partir d'une liste blanche d'éléments et d'attributs : scripts,
 * attributs {@code on*}, liens, images, styles et ressources externes disparaissent.
 */
final class ControleLogo {

  static final int TAILLE_MAX = 1024 * 1024;
  /** Au-delà, un PNG de 1 Mo pourrait demander des gigaoctets une fois décodé. */
  static final int COTE_MAX_PNG = 4096;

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
   * @throws RegleMetierException {@code LOGO_TROP_VOLUMINEUX}, {@code LOGO_FORMAT_INVALIDE},
   *     {@code LOGO_NON_CARRE}
   */
  static Logo controler(byte[] contenu) {
    if (contenu == null || contenu.length == 0) {
      throw formatInvalide();
    }
    if (contenu.length > TAILLE_MAX) {
      throw new RegleMetierException("LOGO_TROP_VOLUMINEUX", "Le logo fait 1 Mo au plus.");
    }
    if (estPng(contenu)) {
      controlerPng(contenu);
      return new Logo(contenu, Logo.PNG);
    }
    byte[] svg = nettoyerSvg(contenu);
    enPng(new Logo(svg, Logo.SVG), 64);
    return new Logo(svg, Logo.SVG);
  }

  /** PNG carré de {@code cote} pixels (SVG rendu), ou le PNG déposé tel quel. */
  static byte[] enPng(Logo logo, int cote) {
    if (Logo.PNG.equals(logo.type())) {
      return logo.contenu();
    }
    PNGTranscoder transcodeur = new PNGTranscoder();
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_WIDTH, (float) cote);
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_HEIGHT, (float) cote);
    transcodeur.addTranscodingHint(SVGAbstractTranscoder.KEY_ALLOW_EXTERNAL_RESOURCES, false);
    try (ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
      transcodeur.transcode(new TranscoderInput(new ByteArrayInputStream(logo.contenu())),
          new TranscoderOutput(sortie));
      return sortie.toByteArray();
    } catch (TranscoderException | IOException | RuntimeException e) {
      throw formatInvalide();
    }
  }

  private static boolean estPng(byte[] contenu) {
    return contenu.length >= 24
        && Arrays.equals(contenu, 0, SIGNATURE_PNG.length, SIGNATURE_PNG, 0, SIGNATURE_PNG.length);
  }

  private static void controlerPng(byte[] contenu) {
    ByteBuffer entete = ByteBuffer.wrap(contenu, 12, 12);
    byte[] type = new byte[4];
    entete.get(type);
    if (!"IHDR".equals(new String(type, StandardCharsets.US_ASCII))) {
      throw formatInvalide();
    }
    int largeur = entete.getInt();
    int hauteur = entete.getInt();
    if (largeur <= 0 || hauteur <= 0) {
      throw formatInvalide();
    }
    if (largeur != hauteur) {
      throw nonCarre(largeur + " × " + hauteur + " px");
    }
    if (largeur > COTE_MAX_PNG) {
      throw new RegleMetierException("LOGO_TROP_VOLUMINEUX",
          "Le logo PNG fait " + COTE_MAX_PNG + " px de côté au plus.");
    }
    try {
      BufferedImage image = ImageIO.read(new ByteArrayInputStream(contenu));
      if (image == null) {
        throw formatInvalide();
      }
    } catch (IOException | RuntimeException e) {
      throw formatInvalide();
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
    verifierCarre(racine);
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

  private static void verifierCarre(Element svg) {
    String viewBox = svg.getAttribute("viewBox").trim();
    if (!viewBox.isEmpty()) {
      String[] v = viewBox.split("[\\s,]+");
      double l = v.length == 4 ? nombre(v[2]) : Double.NaN;
      double h = v.length == 4 ? nombre(v[3]) : Double.NaN;
      if (!(l > 0) || !(h > 0)) {
        throw formatInvalide();
      }
      if (Math.abs(l - h) > 1e-6 * Math.max(l, h)) {
        throw nonCarre("viewBox " + viewBox);
      }
      return;
    }
    String largeur = svg.getAttribute("width").trim();
    String hauteur = svg.getAttribute("height").trim();
    if (largeur.isEmpty() || !largeur.equals(hauteur) || largeur.endsWith("%")) {
      throw nonCarre("sans viewBox carrée");
    }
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

  private static RegleMetierException nonCarre(String detail) {
    return new RegleMetierException("LOGO_NON_CARRE",
        "Le logo doit être carré (" + detail + ").");
  }
}
