// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.P

/** Writes which versions of an act apply on a day and where they differ from the law. */
@Composable
internal fun OnSection(examples: ApiExamples) {
    P {
        Prose(
            """
            The versions of an act that apply on a day. Usually one version applies. On a day on which an original text
            and a consolidated version apply in different languages, the two apply.
            """,
        )
    }
    P {
        Prose(
            """
            If the day is before the first version, the answer is the problem
            [`before-first-version`](#before-first-version).
            """,
        )
    }
    ApiAspect("Members")
    OnMembers()
    P {
        Prose(
            """
            The versions that apply are in `_embedded`, as [`av:version`](#version). The answer links to the act, `up`.
            """,
        )
    }
    P {
        Prose(
            """
            The relation `av:on` gives a resource on a day. On an act, that is the law on a day. On the
            [history](#history) of an act, it is the history on a day.
            """,
        )
    }
    ApiExampleCard(examples.of("act/on"))
}

/** Writes the members of the answer. */
@Composable
private fun OnMembers() {
    ApiMembers {
        ApiMember("day") { Prose("The day asked.") }
        ApiMember("until") {
            Prose("The day on which the next version starts. Null if no version starts later.")
        }
        ApiMember("deferredApplication") { DeferredApplication() }
        ApiMember("provisionalApplication") { ProvisionalApplication() }
        ApiMember("divergences") {
            P {
                Prose(
                    """
                    Where the text of the versions is not the law on the day, because of a pending or a prospective
                    amendment. The act itself is not one of them: see `deferredApplication`. Each has:
                    """,
                )
            }
            DivergenceMembers()
        }
    }
}

/** Writes what deferred application means and the members that describe it. */
@Composable
private fun DeferredApplication() {
    P {
        Prose(
            """
            The deferred application of the act itself: the act is in force, but it does not yet apply in full on the
            day. For example, 2016/679 on 1 March 2017. Null if the act applies in full on the day. It has:
            """,
        )
    }
    ApiMembers {
        ApiMember("inFull") {
            Prose(
                """
                The date from which the act applies in full, as in the dates of `amendments`: `date`, `kind`, `forPart`,
                `provisional` and `clause`.
                """,
            )
        }
        ApiMember("partial") {
            Prose("`true` if a part of the act applies on the day. For example, 2018/1862 on 1 August 2022.")
        }
        ApiMember("languages") { Prose("The languages in which a version gives the text on the day.") }
    }
}

/** Writes what provisional application means and the members that describe it. */
@Composable
private fun ProvisionalApplication() {
    P {
        Prose(
            """
            The provisional application of the act itself: the act applies provisionally on the day, before it enters
            into force, and it is not yet in force. For example, the agreement 22026A00184 on 1 June 2026. Null if the
            act does not apply provisionally on the day. It has:
            """,
        )
    }
    ApiMembers {
        ApiMember("from") {
            Prose("The date from which the act applies provisionally, as in the dates of `amendments`.")
        }
        ApiMember("entryIntoForce") { Prose("Its entry into force. Null if Cellar does not give it.") }
    }
}

/** Writes the members of each divergence. */
@Composable
private fun DivergenceMembers() {
    ApiMembers {
        ApiMember("kind") { DivergenceKinds() }
        ApiMember("act") { Prose("The CELEX number of the act.") }
        ApiMember("cited") {
            Prose("How the Official Journal cites it. For example, `2017/815`.")
        }
        ApiMember("appliesFrom") {
            Prose(
                """
                The day from which the provisions in `places` apply. If `places` is empty, the day from which the whole
                amending act applies. Null for an `undated` one.
                """,
            )
        }
        ApiMember("clause") {
            Prose(
                """
                What sets the day from which the act applies, as the Publications Office writes it. For example,
                `MA V ART 2`.
                """,
            )
        }
        ApiMember("includedIn") {
            Prose(
                """
                The first version that includes its text: `oj`, or its date. Null for a pending amendment that no
                version includes, and for an `undated` one.
                """,
            )
        }
        ApiMember("places") {
            Prose(
                """
                The provisions that the act changes and that are pending or prospective, in the order of the text. Each
                has a `location`, as Cellar gives it, and a `name`, for example `point 4.1.3.3`. Empty if the texts do
                not tell which provisions; then the act is compared as a whole.
                """,
            )
        }
        ApiMember("languages") {
            Prose(
                """
                The languages in which the text is different. An amending act can change the text of some languages
                only.
                """,
            )
        }
    }
}

/** Describes the three kinds of divergence. */
@Composable
private fun DivergenceKinds() {
    Prose(
        """
        `pending`: a pending amendment. The act applies, but the text does not include it. `prospective`: a prospective
        amendment. The text includes it, but the act does not apply yet. `undated`: an undated pending amendment. The
        act is in force and the text does not include it, but Cellar does not give the day from which it applies.
        """,
    )
}
