// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.jmolecules.ddd.annotation.ValueObject;
import org.jspecify.annotations.Nullable;

/**
 * One of an act's own dates, as Cellar types it. It is the date when the act enters into force,
 * applies or takes effect, wholly or in part. For a directive, it can also be the date from which
 * the Member States apply it. It comes with the clause that sets it, and the source that settled
 * its day.
 *
 * <p>Cellar keeps these dates up to date when a later act amends one, or sets a day that a clause
 * leaves to it. For example, a part of 2019/103 applies from 31 December 2021, by its Article 2 as
 * amended by 2020/910. And 2018/1862 applies from 7 March 2023, by its Article 79(5), on the day
 * that Decision 2023/201 set. The per-provision dates of Cellar are not always up to date in this
 * way.
 *
 * @param date the day, or null where Cellar has a placeholder or an impossible date. The clause
 *     still tells where the act sets the date.
 * @param kind what happens on it
 * @param forPart whether it is for a part of the act only. Cellar's code is {@code MA/PART}.
 * @param provisional whether the act applies provisionally from it, before it enters into force. An
 *     international agreement can apply provisionally from a day that a Council decision or a
 *     notice in the Official Journal sets, by Article 218(5) TFEU. For example, the Interim
 *     Agreement on Trade with Mercosur, 2026/184, applies provisionally from 1 May 2026. Cellar's
 *     code is {@code MA/PROV}.
 * @param clause what sets it
 * @param source which source settled {@link #date}
 */
@ValueObject
public record ActDate(
    @Nullable LocalDate date,
    Kind kind,
    boolean forPart,
    boolean provisional,
    Clause clause,
    Source source) {

  public ActDate {
    Objects.requireNonNull(source, "source");
  }

  /** Creates a date that is not provisional, whose source is Cellar. */
  public ActDate(@Nullable LocalDate date, Kind kind, boolean forPart, Clause clause) {
    this(date, kind, forPart, false, clause, Source.CELLAR);
  }

  /** Returns a copy of this date with {@code resolvedDate} and {@code resolvedSource}. */
  public ActDate resolved(@Nullable LocalDate resolvedDate, Source resolvedSource) {
    return new ActDate(resolvedDate, kind, forPart, provisional, clause, resolvedSource);
  }

  /**
   * Which source gave {@link #date}. The constants are declared in order from most certain to least
   * certain, so when more than one date settles a day a page shows the last (least certain) one
   * ({@link #lessCertain}).
   */
  public enum Source {
    /** Recorded by Cellar without conflict, or confirmed by the enacted text. */
    CELLAR,
    /**
     * Computed from the Official Journal publication date and clause, confirmed by the enacted
     * text.
     */
    CLAUSE_AND_JOURNAL,
    /** Read directly from the enacted text of the act. */
    TEXT,
    /**
     * Cellar's stored date and its publication clause contradicted each other and the enacted text
     * did not confirm either.
     */
    NOT_CONFIRMED;

    /** Returns whichever of {@code first} and {@code second} is less certain. */
    public static Source lessCertain(Source first, Source second) {
      return first.ordinal() >= second.ordinal() ? first : second;
    }

    /** Returns the least certain source among {@code dates} that fall on {@code day}. */
    public static Optional<Source> on(List<ActDate> dates, LocalDate day) {
      return dates.stream()
          .filter(d -> day.equals(d.date()))
          .map(ActDate::source)
          .reduce(Source::lessCertain);
    }
  }

  /** What happens on an act's date. */
  public enum Kind {
    /** The act enters into force. Cellar's code {@code EV}. */
    ENTRY_INTO_FORCE,
    /** It applies. Cellar's code {@code MA}. */
    APPLICATION,
    /** It takes effect, as a decision does on its notification. Cellar's code {@code PE}. */
    TAKING_EFFECT,
    /**
     * The Member States apply their measures for a directive from this day. Cellar has it as a date
     * of transposition with the code {@code APPLICATION}. For example, the Member States apply
     * 2019/878 from 29 December 2020, by its Article 2(1). A directive can have more than one such
     * day, and Cellar does not tell if a day is for a part of the directive.
     */
    TRANSPOSITION
  }

  /**
   * What sets a date, as far as Cellar's comment on it says. It holds the day that the date counts
   * from, how many days after that day, the provisions that set it, and the later acts that the
   * comment names: the acts that amended the date, and the acts that set a day that the provisions
   * left to them. Cellar's comment names both in the same way. An act that amends the act of the
   * date amended the date. Another act set the day.
   *
   * @param from the day it counts from, or null when the clause names the date itself
   * @param days how many days after {@code from}, or null for the day itself
   * @param provisions the act's provisions that set it, for example Article 2
   * @param amendedBy later acts that amended the provisions that set it. For example, 2020/910
   *     replaces "31 December 2020" with "31 December 2021" in Article 2 of 2019/103.
   * @param setBy later acts that set the day that the provisions left to them. For example,
   *     Decision 2023/201 sets 7 March 2023, the day from which 2018/1862 applies by its Article
   *     79(5).
   * @param text Cellar's comment as it is, for example {@code DATPUB +20 V ART 2}. It also holds
   *     what the other fields do not hold.
   */
  @ValueObject
  public record Clause(
      @Nullable Anchor from,
      @Nullable Integer days,
      List<Provision> provisions,
      List<ActIdentifier> amendedBy,
      List<ActIdentifier> setBy,
      String text) {
    public Clause {
      provisions = List.copyOf(provisions);
      amendedBy = List.copyOf(amendedBy);
      setBy = List.copyOf(setBy);
      if (days != null && from == null) {
        throw new IllegalArgumentException("Days after nothing: " + text);
      }
    }
  }

  /** A day a date counts from. */
  public enum Anchor {
    /** The act's publication in the Official Journal. Cellar's code {@code DATPUB}. */
    PUBLICATION,
    /** Its notification to those it is addressed to. Cellar's code {@code DATNOT}. */
    NOTIFICATION,
    /** Its own date, when it was adopted or signed. Cellar's code {@code DATDOC}. */
    DOCUMENT
  }

  /**
   * A provision of the act. It is an article by its number, for example 2 or 2.2(f). Or it is an
   * annex, by its number if it has one.
   */
  @ValueObject
  public record Provision(Type type, @Nullable String number) {

    /** An article or an annex. */
    public enum Type {
      ARTICLE,
      ANNEX
    }

    /** Returns how the act cites the provision. For example, "Article 2", "Annex" or "Annex II". */
    public String cited() {
      var name = type.name().charAt(0) + type.name().substring(1).toLowerCase(Locale.ROOT);
      return number == null ? name : name + " " + number;
    }

    /**
     * Returns the provision from the form that {@link #toString} writes, for example "ARTICLE 2" or
     * "ANNEX".
     */
    public static Provision parse(String value) {
      var words = value.split(" ", 2);
      return new Provision(Type.valueOf(words[0]), words.length > 1 ? words[1] : null);
    }

    @Override
    public String toString() {
      return number == null ? type.name() : type.name() + " " + number;
    }
  }
}
