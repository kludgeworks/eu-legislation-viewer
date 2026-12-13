// SPDX-License-Identifier: MIT
@file:JvmName("ActFixtures")

package dev.groknull.kludgeworks.eu.legislation.viewer.comparison.web

import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActAddress
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActDate
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ActIdentifier
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Applying
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Preparation
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.ProvisionId
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Text
import dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.Version
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActPage
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.ActText
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Applicability
import dev.groknull.kludgeworks.eu.legislation.viewer.comparison.Difference
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Element
import dev.groknull.kludgeworks.eu.legislation.viewer.content.Modification
import dev.groknull.kludgeworks.eu.legislation.viewer.content.TextId
import dev.groknull.kludgeworks.eu.legislation.viewer.language.Language
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Words
import dev.groknull.kludgeworks.eu.legislation.viewer.site.render
import java.net.URI
import java.time.Instant
import java.time.LocalDate

// Constructed data in the form of 2015/1998 after 2026/449: not the real act.

private val ADDRESS = ActAddress.parse("/eli/reg_impl/2015/1998/eng/after/32026R0449", null, null).orElseThrow()

private fun reference(
    celex: String,
    cited: String,
) = ActPage.Reference(ActIdentifier(celex), cited, URI.create("https://eur-lex.europa.eu/eli/$celex"))

private val ADOPTED = reference("32015R1998", "2015/1998")
private val EVENT = reference("32019R0413", "2019/413")
private val SELECTED = reference("32026R0449", "2026/449")

private fun line(
    reference: ActPage.Reference,
    title: String,
    day: LocalDate?,
    clauses: List<ActDate>,
    selected: Boolean,
) = ActPage.ActLine(reference, title, reference == ADOPTED, day, clauses, null, selected)

private val ARTICLE_3 =
    ActDate(
        null,
        ActDate.Kind.APPLICATION,
        false,
        ActDate.Clause(
            null,
            null,
            listOf(ActDate.Provision(ActDate.Provision.Type.ARTICLE, "3")),
            listOf(),
            listOf(),
            "Article 3",
        ),
    )

private val LINES =
    listOf(
        line(
            ADOPTED,
            "Commission Implementing Regulation laying down detailed measures",
            LocalDate.parse("2016-02-01"),
            listOf(),
            false,
        ),
        line(EVENT, "Commission Implementing Regulation amending the measures", null, listOf(ARTICLE_3), false),
        line(
            SELECTED,
            "Commission Implementing Regulation amending the measures again",
            LocalDate.parse("2026-03-22"),
            listOf(),
            true,
        ),
    )

private fun version(
    celex: String,
    day: String,
) = Version(Version.Kind.CONSOLIDATED, LocalDate.parse(day), celex, false, listOf(), setOf(Language.ENG), mapOf())

private val TEXTS =
    ActPage.Ready(
        ActPage.StoredText(version("02015R1998-20260101", "2026-01-01"), TextId(1)),
        ActPage.StoredText(version("02015R1998-20261001", "2026-10-01"), TextId(2)),
    )

private fun t(words: String) = Element("t", mapOf("v" to words), listOf(), "")

private val POINT =
    Element(
        "occurrence",
        mapOf("eId" to "anx/pnt_1.2", "kind" to "point", "change" to "1", "changeKind" to "changed"),
        listOf(Element("p", mapOf(), listOf(t("Screening of cabin baggage.")), "")),
        "",
    )

private val TREE =
    Element("legalText", mapOf("kind" to "consolidated"), listOf(Element("body", mapOf(), listOf(POINT), "")), "")

private val DIFFERENCE =
    Difference(
        "anx/pnt_1.2",
        Difference.Kind.CHANGED,
        Difference.Sibling("anx/pnt_1.2", "point", "1.2"),
        POINT,
        3,
        1,
        Difference.Where("anx/pnt_1", null, "anx/pnt_1.2", null),
        Difference.Before.nothing(),
        Difference.Tags.none(),
        null,
        listOf(),
    )

private val CHANGE =
    ActPage.Change(
        DIFFERENCE,
        listOf(
            ActPage.ByAct(
                SELECTED,
                Modification.REPLACED,
                null,
                Applying.From(LocalDate.parse("2026-10-01"), false, listOf()),
            ),
        ),
        listOf(),
        null,
        true,
    )

private val OUTLINE =
    listOf(
        ActPage.Section(
            "anx",
            "annex",
            "ANNEX",
            "",
            false,
            true,
            listOf(ActPage.Section("anx/pnt_1.2", "point", "1.2.", "Screening", true, false, listOf())),
        ),
    )

private fun page(
    texts: ActPage.Texts,
    changes: List<ActPage.Change>,
    lines: List<ActPage.ActLine>,
    corrigenda: List<ActPage.Reference>,
    comparedWith: ActPage.ActLine? = null,
) = ActPage(
    ADOPTED.act(),
    Language.ENG,
    "Commission Implementing Regulation laying down detailed measures for the common basic standards",
    URI.create("https://eur-lex.europa.eu/eli/reg_impl/2015/1998/oj/eng"),
    lines.lastOrNull() ?: LINES.first(),
    comparedWith,
    texts,
    changes,
    OUTLINE,
    listOf(),
    lines,
    corrigenda,
    setOf(Language.ENG, Language.NLD),
)

/** Writes The act with a text ready and one change, which applies from a different day. */
public fun ready(words: Words): String =
    render(words) {
        ActSkipLinks(hasOutline = true)
        val text = ActText(TREE, listOf(ActText.Sign(1, CHANGE, 1)))
        TheAct(ADDRESS, page(TEXTS, listOf(CHANGE), LINES, listOf()), ReadyText(text, null, null))
    }

/**
 * Writes The act compared with the text after 2019/413, with the changes; then the same text with
 * the changes hidden.
 */
public fun compared(words: Words): String =
    render(words) {
        val text = ActText(TREE, listOf(ActText.Sign(1, CHANGE, 1)))
        val compared = ADDRESS.comparedWith(EVENT.act())
        val page = page(TEXTS, listOf(CHANGE), LINES, listOf(), LINES[1])
        TheAct(compared, page, ReadyText(text, null, null))
        TheAct(compared.withChanges(false), page, ReadyText(ActText(TREE, listOf()), null, null))
    }

/** Writes The act of an act that no act changed, with a corrigendum. */
public fun unamended(words: Words): String =
    render(words) {
        val corrigendum = reference("32015R1998R(02)", "Corrigendum 2 to 2015/1998")
        TheAct(
            ADDRESS.adopted(),
            page(ActPage.Ready(null, TEXTS.later()), listOf(), listOf(), listOf(corrigendum)),
            ReadyText(ActText(TREE, listOf()), null, null),
        )
    }

/** Writes The act while its texts are prepared, the text failed, or no text has the act. */
public fun states(words: Words): String =
    render(words) {
        val preparation =
            Preparation(
                ADOPTED.act(),
                Language.ENG,
                Instant.EPOCH,
                null,
                linkedMapOf(TEXTS.later().version() to Text.Waiting(0) as Text),
                listOf(),
                0,
            )
        TheAct(ADDRESS, page(ActPage.Preparing(preparation), listOf(), LINES, listOf()), null)
        TheAct(ADDRESS, page(ActPage.Failed(preparation), listOf(), LINES, listOf()), null)
        TheAct(ADDRESS, page(ActPage.NoText(), listOf(), LINES, listOf()), null)
    }

/** Writes the page for an address with no page, and for an act that no one has. */
public fun missing(words: Words): String =
    render(words) {
        NoPage("act.none.page")
        NoPage("act.none.act")
    }

/** Writes the page for an act that the Publications Office did not answer about in time. */
public fun notAnswered(words: Words): String = render(words) { NotAnswered("/eli/reg_impl/2015/1998/eng") }

/** Writes the language links of The act, as the site bar shows them. */
public fun languages(words: Words): String = render(words) { Languages(ADDRESS, setOf(Language.ENG, Language.NLD)) }

/** Writes one change with two amending acts, one with an event that sets its day. */
public fun openChange(words: Words): String =
    render(words) {
        val by = CHANGE.madeBy().single()
        val day = requireNotNull(by.different())
        val dated = Applicability.Applies(SELECTED.act(), day, listOf(), listOf(), listOf())
        val event = Applying.SetBy(listOf(ARTICLE_3))
        val changed =
            ActPage.Change(
                DIFFERENCE,
                listOf(
                    ActPage.ByAct(SELECTED, by.modification(), dated, day),
                    ActPage.ByAct(
                        EVENT,
                        Modification.AMENDED,
                        Applicability.Applies(EVENT.act(), event, ARTICLE_3.clause().provisions(), listOf(), listOf()),
                        null,
                    ),
                ),
                listOf(),
                null,
                true,
            )
        val opened = ActPage.OpenChange(changed, null, null)
        OpenChange(
            ActDetail.Wording(
                ActDetailAddress(ADDRESS, changed.id(), null, null),
                opened,
                opened.provision(),
                null,
                null,
            ),
        )
    }

/** Writes the history mark and its open panel. */
public fun provisionHistory(words: Words): String =
    render(words) {
        val provision = ProvisionId.Occurrence(DIFFERENCE.eId())
        val address = ActDetailAddress(ADDRESS, null, provision, null)
        val history =
            ActPage.History(
                provision,
                ActPage.Citation.of("point", "1.2"),
                listOf(
                    ActPage.HistoryEntry(EVENT, listOf(Modification.REPLACED), Applying.SetBy(listOf(ARTICLE_3))),
                ),
            )
        HistoryTag(address, ActDetail.History(address, history))
    }
