// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import dev.groknull.kludgeworks.eu.legislation.viewer.site.MonoLink
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Writes which versions of an act apply on a day and where they differ from the law. */
@Composable
internal fun OnSection(examples: ApiExamples) {
    P {
        Text(
            "The versions of an act that apply on a day. Usually one version applies." +
                " On a day on which an original text and a consolidated version apply in different languages," +
                " the two apply.",
        )
    }
    P {
        Text("If the day is before the first version, the answer is the problem ")
        MonoLink("#before-first-version", "before-first-version")
        Text(".")
    }
    ApiAspect("Members")
    OnMembers()
    P {
        Text("The versions that apply are in ")
        Mono("_embedded")
        Text(", as ")
        MonoLink("#version", "av:version")
        Text(". The answer links to the act, ")
        Mono("up")
        Text(".")
    }
    P {
        Text("The relation ")
        Mono("av:on")
        Text(" gives a resource on a day. On an act, that is the law on a day. On the ")
        A("#history") { Text("history") }
        Text(" of an act, it is the history on a day.")
    }
    ApiExampleCard(examples.of("act/on"))
}

/** Writes the members of the answer. */
@Composable
private fun OnMembers() {
    ApiMembers {
        ApiMember("day") { Text("The day asked.") }
        ApiMember("until") {
            Text("The day on which the next version starts. Null if no version starts later.")
        }
        ApiMember("deferredApplication") { DeferredApplication() }
        ApiMember("provisionalApplication") { ProvisionalApplication() }
        ApiMember("divergences") {
            P {
                Text(
                    "Where the text of the versions is not the law on the day, because of a pending or a" +
                        " prospective amendment. The act itself is not one of them: see ",
                )
                Mono("deferredApplication")
                Text(". Each has:")
            }
            DivergenceMembers()
        }
    }
}

/** Writes what deferred application means and the members that describe it. */
@Composable
private fun DeferredApplication() {
    P {
        Text(
            "The deferred application of the act itself: the act is in force, but it does not yet apply in full" +
                " on the day. For example, 2016/679 on 1 March 2017. Null if the act applies in full on the day." +
                " It has:",
        )
    }
    ApiMembers {
        ApiMember("inFull") {
            Text("The date from which the act applies in full, as in the dates of ")
            Mono("amendments")
            Text(": ")
            Mono("date")
            Text(", ")
            Mono("kind")
            Text(", ")
            Mono("forPart")
            Text(", ")
            Mono("provisional")
            Text(" and ")
            Mono("clause")
            Text(".")
        }
        ApiMember("partial") {
            Mono("true")
            Text(" if a part of the act applies on the day. For example, 2018/1862 on 1 August 2022.")
        }
        ApiMember("languages") { Text("The languages in which a version gives the text on the day.") }
    }
}

/** Writes what provisional application means and the members that describe it. */
@Composable
private fun ProvisionalApplication() {
    P {
        Text(
            "The provisional application of the act itself: the act applies provisionally on the day," +
                " before it enters into force, and it is not yet in force. For example, the agreement 22026A00184" +
                " on 1 June 2026. Null if the act does not apply provisionally on the day. It has:",
        )
    }
    ApiMembers {
        ApiMember("from") {
            Text("The date from which the act applies provisionally, as in the dates of ")
            Mono("amendments")
            Text(".")
        }
        ApiMember("entryIntoForce") { Text("Its entry into force. Null if Cellar does not give it.") }
    }
}

/** Writes the members of each divergence. */
@Composable
private fun DivergenceMembers() {
    ApiMembers {
        ApiMember("kind") { DivergenceKinds() }
        ApiMember("act") { Text("The CELEX number of the act.") }
        ApiMember("cited") {
            Text("How the Official Journal cites it. For example, ")
            Mono("2017/815")
            Text(".")
        }
        ApiMember("appliesFrom") {
            Text("The day from which the provisions in ")
            Mono("places")
            Text(" apply. If ")
            Mono("places")
            Text(" is empty, the day from which the whole amending act applies. Null for an ")
            Mono("undated")
            Text(" one.")
        }
        ApiMember("clause") {
            Text("What sets the day from which the act applies, as the Publications Office writes it. For example, ")
            Mono("MA V ART 2")
            Text(".")
        }
        ApiMember("includedIn") {
            Text("The first version that includes its text: ")
            Mono("oj")
            Text(", or its date. Null for a pending amendment that no version includes, and for an ")
            Mono("undated")
            Text(" one.")
        }
        ApiMember("places") {
            Text(
                "The provisions that the act changes and that are pending or prospective, in the order of the text." +
                    " Each has a ",
            )
            Mono("location")
            Text(", as Cellar gives it, and a ")
            Mono("name")
            Text(", for example ")
            Mono("point 4.1.3.3")
            Text(". Empty if the texts do not tell which provisions; then the act is compared as a whole.")
        }
        ApiMember("languages") {
            Text(
                "The languages in which the text is different." +
                    " An amending act can change the text of some languages only.",
            )
        }
    }
}

/** Describes the three kinds of divergence. */
@Composable
private fun DivergenceKinds() {
    Mono("pending")
    Text(": a pending amendment. The act applies, but the text does not include it. ")
    Mono("prospective")
    Text(": a prospective amendment. The text includes it, but the act does not apply yet. ")
    Mono("undated")
    Text(
        ": an undated pending amendment. The act is in force and the text does not include it," +
            " but Cellar does not give the day from which it applies.",
    )
}
