// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.language;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.jmolecules.ddd.annotation.ValueObject;

/**
 * One of the 24 official languages of the EU. It has the code of the EU's language authority table,
 * which Cellar uses, for example ENG. It also has its ISO 639-1 code, which the legal text uses in
 * {@code xml:lang}, for example en.
 */
@ValueObject
public enum Language {
  BUL("bg", "Bulgarian", "български", "Официален вестник на Европейския съюз", "Серия %s"),
  CES("cs", "Czech", "čeština", "Úřední věstník Evropské unie", "Řada %s"),
  DAN("da", "Danish", "dansk", "Den Europæiske Unions Tidende", "%s-udgaven"),
  DEU("de", "German", "Deutsch", "Amtsblatt der Europäischen Union", "Reihe %s"),
  ELL("el", "Greek", "ελληνικά", "Επίσημη Εφημερίδα της Ευρωπαϊκής Ένωσης", "Σειρά %s"),
  ENG("en", "English", "English", "Official Journal of the European Union", "%s series"),
  EST("et", "Estonian", "eesti keel", "Euroopa Liidu Teataja", "%s-seeria"),
  FIN("fi", "Finnish", "suomi", "Euroopan unionin virallinen lehti", "%s-sarja"),
  FRA("fr", "French", "français", "Journal officiel de l'Union européenne", "Série %s"),
  GLE("ga", "Irish", "Gaeilge", "Iris Oifigiúil an Aontais Eorpaigh", "Sraith %s"),
  HRV("hr", "Croatian", "hrvatski", "Službeni list Europske unije", "Serija %s"),
  HUN("hu", "Hungarian", "magyar", "Az Európai Unió Hivatalos Lapja", "%s sorozat"),
  ITA("it", "Italian", "italiano", "Gazzetta ufficiale dell'Unione europea", "Serie %s"),
  LAV("lv", "Latvian", "latviešu valoda", "Eiropas Savienības Oficiālais Vēstnesis", "%s sērija"),
  LIT("lt", "Lithuanian", "lietuvių kalba", "Europos Sąjungos oficialusis leidinys", "%s serija"),
  MLT("mt", "Maltese", "Malti", "Il-Ġurnal Uffiċjali tal-Unjoni Ewropea", "Is-serje %s"),
  NLD("nl", "Dutch", "Nederlands", "Publicatieblad van de Europese Unie", "%s-serie"),
  POL("pl", "Polish", "polski", "Dziennik Urzędowy Unii Europejskiej", "Seria %s"),
  POR("pt", "Portuguese", "português", "Jornal Oficial da União Europeia", "Série %s"),
  RON("ro", "Romanian", "română", "Jurnalul Oficial al Uniunii Europene", "Seria %s"),
  SLK("sk", "Slovak", "slovenčina", "Úradný vestník Európskej únie", "Séria %s"),
  SLV("sl", "Slovenian", "slovenščina", "Uradni list Evropske unije", "Serija %s"),
  SPA("es", "Spanish", "español", "Diario Oficial de la Unión Europea", "Serie %s"),
  SWE("sv", "Swedish", "svenska", "Europeiska unionens officiella tidning", "%s-serien");

  /**
   * The EU's protocol order. It sorts the languages by their names in themselves, as section 7.2.1
   * of the Interinstitutional Style Guide says. EUR-Lex lists the languages in this order.
   */
  private static final List<Language> PROTOCOL =
      List.of(
          BUL, SPA, CES, DAN, DEU, EST, ELL, ENG, FRA, GLE, HRV, ITA, LAV, LIT, HUN, MLT, NLD, POL,
          POR, RON, SLK, SLV, FIN, SWE);

  private final String iso;
  private final String english;
  private final String endonym;
  private final String journal;
  private final String series;

  Language(String iso, String english, String endonym, String journal, String series) {
    this.iso = iso;
    this.english = english;
    this.endonym = endonym;
    this.journal = journal;
    this.series = series;
  }

  /**
   * Returns the 24 languages in the EU's protocol order. For example, български, español, čeština …
   * suomi, svenska.
   */
  public static List<Language> inProtocolOrder() {
    return PROTOCOL;
  }

  /**
   * Returns its name in English, for example Irish. The reason why a version lacks the language
   * uses this name.
   */
  public String english() {
    return english;
  }

  /** Returns the code of the EU authority table, for example ENG. Cellar names the language so. */
  public String code() {
    return name();
  }

  /**
   * Returns the ISO 639-1 code, for example en. The {@code xml:lang} of the legal text and the
   * language tags of HTTP and of the API use this code.
   */
  public String iso() {
    return iso;
  }

  /**
   * Returns its name in itself, for example English, Deutsch or français. EUR-Lex lists the
   * languages by this name.
   */
  public String endonym() {
    return endonym;
  }

  /**
   * Returns the name of the Official Journal in this language, as its header prints it. Since the
   * Treaty of Nice, on 1 February 2003, the name is "Official Journal of the European Union".
   */
  public String journal() {
    return journal;
  }

  /**
   * Returns the name of a series of the Official Journal in this language, as the header of an act
   * published on its own prints it (from 1 October 2023). For example, "L series" in English,
   * "Série L" in French and "L-udgaven" in Danish. The words come from the header of 32024D2181 (L)
   * and of C/2024/4016 (C) in Cellar.
   *
   * @param letter the letter of the series, for example L or C
   */
  public String series(String letter) {
    return series.formatted(letter);
  }

  /**
   * Returns the language with this code of the EU authority table, in upper or lower case. For
   * example, ENG, or eng as an ELI has it.
   */
  public static Language ofCode(String code) {
    return Arrays.stream(values())
        .filter(language -> language.name().equalsIgnoreCase(code))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not an official EU language: " + code));
  }

  /** Returns the language with this ISO 639-1 code, for example en, in upper or lower case. */
  public static Language ofIso(String iso) {
    return Arrays.stream(values())
        .filter(language -> language.iso.equals(iso.toLowerCase(Locale.ROOT)))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not an official EU language: " + iso));
  }
}
