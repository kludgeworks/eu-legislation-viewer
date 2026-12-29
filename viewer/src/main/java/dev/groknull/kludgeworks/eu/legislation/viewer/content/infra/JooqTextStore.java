// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.content.infra;

import static dev.groknull.kludgeworks.eu.legislation.viewer.content.infra.jooq.Tables.TEXT;
import static org.jooq.impl.DSL.currentInstant;
import static org.jooq.impl.DSL.function;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.val;

import com.github.luben.zstd.Zstd;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outline;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Outlined;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Tagging;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextOfAVersion;
import dev.groknull.kludgeworks.eu.legislation.viewer.content.application.TextStore;
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Keeps the texts in Postgres, in the table {@code text}, with jOOQ. The table is in {@code
 * db/migration/content}.
 *
 * <ul>
 *   <li>A text is one row, by its identity, which Postgres gives. The version and language are
 *       unique.
 *   <li>It compresses the JSON of each text with zstd. Postgres can compress only with pglz or lz4,
 *       which take about 60% more space.
 *   <li>It keeps the outline and the tags of a text in the column {@code outline}, as one JSON
 *       object. It has the members {@code entries}, {@code eIds} and {@code live} of the outline,
 *       and the members {@code tags} and {@code rules}.
 * </ul>
 */
@Repository
class JooqTextStore implements TextStore {

  /** The compression level of zstd: its default, fast to write and to read. */
  private static final int LEVEL = 3;

  /**
   * The member of an outline's JSON that holds the version of the outline rules that made it. An
   * outline kept before it had this member has none.
   */
  private static final String RULES = "rules";

  /** The member of an outline's JSON that holds the tags of the text. */
  private static final String TAGS = "tags";

  private final DSLContext db;
  private final JsonMapper json;

  JooqTextStore(DSLContext db, JsonMapper json) {
    this.db = db;
    this.json = json;
  }

  /**
   * {@inheritDoc}
   *
   * <p>{@code select … for update} locks only a row that exists. Two writers of a text not yet
   * stored would both find no row and both insert, and one would fail on the unique version and
   * language. So it first takes a transaction-scoped advisory lock on the version and language,
   * which holds whether the row exists or not.
   */
  @Override
  public Optional<Kept> lock(String celex, Language language) {
    db.select(
            function(
                "pg_advisory_xact_lock",
                Object.class,
                function(
                    "hashtextextended",
                    Long.class,
                    val("content.text " + celex + " " + language.code()),
                    inline(0L))))
        .fetch();
    return db.select(TEXT.ID, TEXT.DIGEST)
        .from(TEXT)
        .where(TEXT.CELEX.eq(celex), TEXT.LANGUAGE_CODE.eq(language))
        .forUpdate()
        .fetchOptional(row -> new Kept(row.value1(), row.value2()));
  }

  @Override
  public Added add(
      String celex,
      Language language,
      String converter,
      byte[] digest,
      Outlined outlined,
      String rules,
      byte[] json) {
    var body = Zstd.compress(json, LEVEL);
    var id =
        db.insertInto(TEXT)
            .set(TEXT.CELEX, celex)
            .set(TEXT.LANGUAGE_CODE, language)
            .set(TEXT.DIGEST, digest)
            .set(TEXT.CONVERTER, converter)
            .set(TEXT.STORED_AT, currentInstant())
            .set(TEXT.OUTLINE, outline(outlined, rules))
            .set(TEXT.BODY, body)
            .returning(TEXT.ID)
            .fetchSingle(TEXT.ID);
    return new Added(Objects.requireNonNull(id), body.length);
  }

  @Override
  public void remove(TextId text) {
    db.deleteFrom(TEXT).where(TEXT.ID.eq(text)).execute();
  }

  @Override
  public Map<Language, TextId> remove(String celex) {
    return db.deleteFrom(TEXT)
        .where(TEXT.CELEX.eq(celex))
        .returningResult(TEXT.LANGUAGE_CODE, TEXT.ID)
        .fetchMap(TEXT.LANGUAGE_CODE, TEXT.ID);
  }

  @Override
  public Optional<byte[]> json(TextId text) {
    return db.select(TEXT.BODY)
        .from(TEXT)
        .where(TEXT.ID.eq(text))
        .fetchOptional(row -> decompress(row.value1()));
  }

  /**
   * {@inheritDoc}
   *
   * <p>The version of the rules is the member {@code rules} of the outline's JSON, and the tags are
   * its member {@code tags}.
   */
  @Override
  public Optional<Outlined> outline(TextId text, String rules) {
    return db.select(TEXT.OUTLINE)
        .from(TEXT)
        .where(TEXT.ID.eq(text))
        .fetchOptional(row -> json.readTree(row.value1().data()))
        .filter(tree -> tree.has(RULES) && rules.equals(tree.get(RULES).asString()))
        .map(tree -> {
          // Read the tags first: without removes the members from the tree itself
          var tags = json.treeToValue(tree.get(TAGS), Tagging.class);
          return new Outlined(
              json.treeToValue(((ObjectNode) tree).without(List.of(RULES, TAGS)), Outline.class),
              tags);
        });
  }

  @Override
  public void outline(TextId text, Outlined outlined, String rules) {
    db.update(TEXT).set(TEXT.OUTLINE, outline(outlined, rules)).where(TEXT.ID.eq(text)).execute();
  }

  /**
   * Returns the JSON of the outline and the tags of {@code outlined}, with the version of the
   * {@code rules} that made them.
   */
  private JSONB outline(Outlined outlined, String rules) {
    ObjectNode tree = json.valueToTree(outlined.outline());
    tree.set(TAGS, json.valueToTree(outlined.tags()));
    tree.put(RULES, rules);
    return JSONB.valueOf(json.writeValueAsString(tree));
  }

  @Override
  public boolean contains(TextId text) {
    return db.fetchExists(TEXT, TEXT.ID.eq(text));
  }

  @Override
  public Optional<TextOfAVersion> versionOf(TextId text) {
    return db.select(TEXT.CELEX, TEXT.LANGUAGE_CODE)
        .from(TEXT)
        .where(TEXT.ID.eq(text))
        .fetchOptional(row -> new TextOfAVersion(row.value1(), row.value2()));
  }

  @Override
  public Map<String, TextId> texts(Collection<String> celexes, Language language) {
    return db.select(TEXT.CELEX, TEXT.ID)
        .from(TEXT)
        .where(TEXT.CELEX.in(celexes), TEXT.LANGUAGE_CODE.eq(language))
        .fetchMap(TEXT.CELEX, TEXT.ID);
  }

  private static byte[] decompress(byte[] body) {
    return Zstd.decompress(body, Math.toIntExact(Zstd.getFrameContentSize(body)));
  }
}
