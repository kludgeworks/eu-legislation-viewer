// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text
import org.jetbrains.compose.web.dom.Ul

/** Writes the history resource, its links and its examples. */
@Composable
internal fun HistorySection(examples: ApiExamples) {
    P {
        Text(
            "The history of an act, by its changes to the text in one language: the state of the act" +
                " itself for each day, and the state of each act that amends it. An amending act can" +
                " change the text of some languages only, so the history is of one language. It links to" +
                " the act, ",
        )
        Mono("up")
        Text(".")
    }
    HistoryMembers()
    HistoryLinks()
    ApiExampleCard(examples.of("act/history"))
    HistoryOnDay(examples)
    HistoryBetweenDays(examples)
    HistoryAmendingAct(examples)
    HistoryProvision(examples)
}

/** Writes the members of the history of an act. */
@Composable
private fun HistoryMembers() {
    ApiAspect("Members")
    ApiMembers {
        ApiMember("state") {
            P { Text("The states of the act itself, as periods in order. Each has:") }
            ApiMembers {
                ApiMember("from") {
                    Text("The first day of the period. Null if it has no start.")
                }
                ApiMember("until") {
                    Text("The first day of the next period. Null if it has no end.")
                }
                ApiMember("value") {
                    Text("The state of the act in the period, as in the history on a day.")
                }
            }
        }
        ApiMember("amendingActs") {
            P { Text("Each amending act, oldest first. Each has:") }
            ApiMembers {
                ApiMember("celex") { Text("Its CELEX number.") }
                ApiMember("state") {
                    Text("Its state as a whole, as periods in order. The ")
                    Mono("value")
                    Text(" of a period is the code of the state.")
                }
            }
        }
    }
}

/** Writes the links to the history on a day and the history of two days. */
@Composable
private fun HistoryLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("av:on") {
            Text("The history on a day. A template with one variable, ")
            Mono("day")
            Text(". For example, ")
            Mono("2022-02-14")
            Text(".")
        }
        ApiMember("av:between") {
            Text("The history of two days. A template with two variables, ")
            Mono("from")
            Text(" and ")
            Mono("to")
            Text(".")
        }
    }
}

/** Writes the history on a day. */
private object HistoryOnDay {
    /** Writes the history on a day, its links and its example. */
    @Composable
    operator fun invoke(examples: ApiExamples) {
        ApiAspect("The history on a day")
        P {
            Text("The same history, read for one day. It links to the history, ")
            Mono("up")
            Text(". It gives each fact that the History page of the act shows.")
        }
        HistoryDayMembers()
        HistoryDayLinks()
        ApiExampleCard(examples.of("act/history-on"))
    }

    /** Writes the members of the history on a day. */
    @Composable
    private fun HistoryDayMembers() {
        ApiMembers {
            ApiMember("day") { Text("The day asked. With two days, the second day.") }
            ApiMember("first") { Text("The first of two days. Null for one day.") }
            ApiMember("act") {
                HistoryDayAct()
            }
            ApiMember("state") {
                HistoryDayState()
            }
            ApiMember("repealedBy") {
                Text("The acts that repealed the act, each cited as ")
                Mono("act")
                Text(" is.")
            }
            ApiMember("dates") {
                Text("The dates of the act itself, as in the ")
                A("#amendments") { Text("amendments") }
                Text(".")
            }
            ApiMember("unknownDays") {
                Text(
                    "The provisions that set a day from which the act applies, where the data does not" +
                        " give the day.",
                )
            }
            ApiMember("amendingActs") {
                HistoryDayAmendingActs()
            }
            ApiMember("between") {
                HistoryDayComparison()
            }
            ApiMember("corrigenda") {
                Text("The corrigenda of the act. Each has the members of ")
                Mono("act")
                Text(" above, and ")
                Mono("places")
                Text(": the provisions that it corrects, in words.")
            }
        }
    }

    /** Writes how the act is cited and where it was published. */
    @Composable
    private fun HistoryDayAct() {
        P { Text("How the act is cited and where it was published. It has:") }
        ApiMembers {
            ApiMember("celex") { Text("Its CELEX number.") }
            ApiMember("cited") {
                Text("How it is cited. For example, ")
                Mono("2022/1190")
                Text(".")
            }
            ApiMember("title, titleLanguage") {
                Text(
                    "Its title and the code of the language of the title. The title is in the language of" +
                        " the history if the catalogue has it in that language. If not, it is in English." +
                        " Null if the catalogue has no title.",
                )
            }
            ApiMember("journal") {
                Text("Its place in the Official Journal: ")
                Mono("series")
                Text(", ")
                Mono("number")
                Text(" or ")
                Mono("issue")
                Text(", the day ")
                Mono("published")
                Text(", and the ")
                Mono("reference")
                Text(" as the Journal cites it. Null if the catalogue does not give it.")
            }
            ApiMember("eurLex") { Text("Its address on EUR-Lex.") }
        }
    }

    /** Writes the state of the act on the day and the facts that give it. */
    @Composable
    private fun HistoryDayState() {
        P {
            Text(
                "The state of the act itself on the day, with the facts that give it. A fact that does" +
                    " not belong to the state is null. It has:",
            )
        }
        ApiMembers {
            ApiMember("state") {
                Mono("not_in_force")
                Text(": the act is not yet in force. ")
                Mono("not_applying")
                Text(": the act is in force, and it does not apply yet. ")
                Mono("in_part")
                Text(": the act applies in part. ")
                Mono("applies")
                Text(": the act applies. ")
                Mono("applies_provisionally")
                Text(": the act applies provisionally, before it enters into force. It is not yet in force. ")
                Mono("no_longer_in_force")
                Text(": the act is no longer in force. ")
                Mono("not_known")
                Text(": the data does not tell the state.")
            }
            ApiMember("entryIntoForce") {
                Text("The entry into force, for an act that is not yet in force.")
            }
            ApiMember("appliesFrom") {
                Text("The day from which the act applies, if it applies from one day.")
            }
            ApiMember("appliesInFullFrom") {
                Text("The day from which the whole act applies, for an act that applies in part.")
            }
            ApiMember("endOfValidity") {
                Text("The end of validity, for an act that is no longer in force.")
            }
            ApiMember("repealedBy") { Text("The CELEX numbers of the acts that repealed it.") }
            ApiMember("notKnownBecause") {
                Text("Why the data does not tell the state. For example, ")
                Mono("a_clause_sets_the_day")
                Text(".")
            }
        }
    }

    /** Writes the members of each amending act in the history on a day. */
    @Composable
    private fun HistoryDayAmendingActs() {
        P {
            Text("Each amending act, oldest first, in its state on the day. Each has the members of ")
            Mono("act")
            Text(" above, and:")
        }
        ApiMembers {
            ApiMember("state") {
                Text("Its state as a whole, as a code of the states above.")
            }
            ApiMember("applies") { Text("How many of its changes apply.") }
            ApiMember("notApplying") { Text("How many of its changes do not apply yet.") }
            ApiMember("notKnown") {
                Text("How many of its changes have a state that the data does not tell.")
            }
            ApiMember("changes") {
                Text("How many changes it makes to the text in the language.")
            }
            ApiMember("applying") {
                Text("When it applies, as its dates tell. Null if the data has no dates of it. Its ")
                Mono("kind")
                Text(" is ")
                Mono("from")
                Text(" (it applies from one ")
                Mono("day")
                Text("), ")
                Mono("from_more_than_one_day")
                Text(" (its parts apply from the ")
                Mono("days")
                Text("), ")
                Mono("set_by")
                Text(" (a provision sets the day, and the data does not give it) or ")
                Mono("in_force")
                Text(" (the data gives only the entry into force, as ")
                Mono("day")
                Text("). Its ")
                Mono("dates")
                Text(" are as the dates of the act.")
            }
        }
    }

    /** Writes what the history gives for the time between two days. */
    @Composable
    private fun HistoryDayComparison() {
        Text("For two days: ")
        Mono("textOnTheFirstDay")
        Text(", ")
        Mono("true")
        Text(
            " if the act has a text on the first day, and the CELEX numbers of the amending acts between" +
                " the days, ",
        )
        Mono("amendingActs")
        Text(". Null for one day.")
    }

    /** Writes the links from the history on a day. */
    @Composable
    private fun HistoryDayLinks() {
        ApiAspect("Links")
        ApiMembers {
            ApiMember("av:amending") {
                Text(
                    "One amending act in the history on the day, with each of its changes. A template" +
                        " with one variable, ",
                )
                Mono("amending")
                Text(": the CELEX number of the amending act. For example, ")
                Mono("32019R0103")
                Text(". The history of two days does not have this link.")
            }
            ApiMember("av:provision", id = "provision") {
                Text("The history of one provision of the text of the day. A template with one variable, ")
                Mono("provision")
                Text(": the path of the provision. For example, ")
                Mono("art_6/par_2")
                Text(". The history of two days does not have this link.")
            }
        }
    }
}

/** Writes the history of two days and its example. */
@Composable
private fun HistoryBetweenDays(examples: ApiExamples) {
    ApiAspect("The history of two days")
    P {
        Text("The same members as the history on a day, for two days in their order. The ")
        Mono("state")
        Text(" is null. The amending acts are in their state on the second day.")
    }
    ApiExampleCard(examples.of("act/history-between"))
}

/** Writes the history of one amending act on a day. */
private object HistoryAmendingAct {
    /** Writes the history of one amending act on a day and its example. */
    @Composable
    operator fun invoke(examples: ApiExamples) {
        ApiAspect("One amending act in the history on a day")
        P {
            Text(
                "The state of one amending act on the day, and each of its changes to the text in the" +
                    " language with its state. It links to the history on the day, ",
            )
            Mono("up")
            Text(
                ". It gives each fact that the page of the amending act shows. An act that does not amend" +
                    " the act in the language answers 404.",
            )
        }
        HistoryAmendingMembers()
        ApiExampleCard(examples.of("act/history-amending"))
    }

    /** Writes the members of one amending act in the history on a day. */
    @Composable
    private fun HistoryAmendingMembers() {
        ApiMembers {
            ApiMember("day") { Text("The day asked.") }
            ApiMember("act") {
                Text("How the amending act is cited and where it was published, with the members of ")
                Mono("act")
                Text(" above.")
            }
            ApiMember("amends") { Text("The act that it amends, with the same members.") }
            ApiMember("state, applies, notApplying, notKnown, applying") {
                Text("As the members of an amending act in the history on a day.")
            }
            ApiMember("inTheOrderOfTheText") {
                Mono("true")
                Text(
                    " if the changes are in the order of the text. They are in the order of the data" +
                        " while no text of the act is prepared.",
                )
            }
            ApiMember("wording") {
                Text("The two texts that show the wording of the changes: ")
                Mono("from")
                Text(", the date of the version before the first version with the amending act, and ")
                Mono("to")
                Text(
                    ", the date of that first version. The comparison of the two days shows each change." +
                        " Null if no version has the amending act, or if one of the two texts is not prepared.",
                )
            }
            ApiMember("changes") {
                HistoryAmendingChanges()
            }
            ApiMember("parts") {
                HistoryAmendingParts()
            }
            ApiMember("otherActs") {
                Text("The CELEX numbers of the other acts that the first version with the amending act has.")
            }
            ApiMember("corrigenda") {
                Text("The corrigenda of the amending act, as the corrigenda of the act above.")
            }
        }
    }

    /** Writes the members of each change to the text. */
    @Composable
    private fun HistoryAmendingChanges() {
        P { Text("Each change of the amending act to the text in the language. Each has:") }
        ApiMembers {
            ApiMember("place") {
                Text("Where, in words. For example, ")
                Mono("Article 3, point 8")
                Text(". Empty where the data has no name.")
            }
            ApiMember("location") { Text("Where, as Cellar codes it.") }
            ApiMember("role") {
                HistoryChangeRole()
            }
            ApiMember("from, until, languages") {
                Text(
                    "As the members of an amendment: the days as Cellar has them, and the only languages" +
                        " that it changes.",
                )
            }
            ApiMember("appliesFrom") {
                Text(
                    "The day from which the change applies, as the dates of the amending act tell. Null" +
                        " if the data does not give one day.",
                )
            }
            ApiMember("state") {
                Text("The state of the change on the day, with the members of ")
                Mono("state")
                Text(" above.")
            }
            ApiMember("occurrences") {
                Text(
                    "The eIds of the occurrences of the two texts that are the change. Empty if the two" +
                        " texts are not prepared.",
                )
            }
        }
    }

    /** Writes the codes for what an amending act did to the text. */
    @Composable
    private fun HistoryChangeRole() {
        Text("What the act did: ")
        Mono("replacement")
        Text(", ")
        Mono("addition")
        Text(", ")
        Mono("deletion")
        Text(", ")
        Mono("repeal")
        Text(", ")
        Mono("amendment")
        Text(", ")
        Mono("extension")
        Text(", ")
        Mono("suspension")
        Text(", ")
        Mono("deferral")
        Text(" or ")
        Mono("other")
        Text(".")
    }

    /** Writes how the changes are grouped by the day from which they apply. */
    @Composable
    private fun HistoryAmendingParts() {
        Text("The changes by the day from which they apply, in the order of the days. Each has ")
        Mono("from")
        Text(", the day, ")
        Mono("changes")
        Text(", how many changes apply from it, and ")
        Mono("state")
        Text(
            ", the state on the day of a change that applies from it. The changes with no such day are" +
                " last, with a null ",
        )
        Mono("from")
        Text(" and a null ")
        Mono("state")
        Text(".")
    }
}

/** Writes the history of one provision on a day. */
private object HistoryProvision {
    /** Writes the history of one provision on a day and its example. */
    @Composable
    operator fun invoke(examples: ApiExamples) {
        ApiAspect("The history of one provision on a day")
        P {
            Text(
                "The acts that changed one provision of the text of the day, each with the state of its" +
                    " change on the day. It links to the history on the day, ",
            )
            Mono("up")
            Text(
                ". It gives each fact that the history of the provision on the Read page shows. The path" +
                    " of the provision is one of these:",
            )
        }
        Ul {
            Li {
                Text("The eId of a provision of the text. For example, ")
                Mono("art_6/par_2")
                Text(".")
            }
            Li {
                Mono("deleted/")
                Text(" and the eId of a deleted provision that the text keeps. For example, ")
                Mono("deleted/anx/pnt_6.1.3")
                Text(
                    ". The text can also have a provision with the same eId that an act inserted after" +
                        " the deletion. Each of the two has its own history, and a change is not in the two" +
                        " histories.",
                )
            }
            Li {
                Mono("title")
                Text(": the title of the act.")
            }
        }
        P {
            Text(
                "A path that the text of the day does not have answers 404. A text that is not prepared" +
                    " answers 404.",
            )
        }
        HistoryProvisionMembers()
        ApiExampleCard(examples.of("act/history-provision"))
    }

    /** Writes the members of the history of one provision. */
    @Composable
    private fun HistoryProvisionMembers() {
        ApiMembers {
            ApiMember("day") { Text("The day asked.") }
            ApiMember("provision") { Text("The path of the provision.") }
            ApiMember("text") {
                Text("The date of the version that has the provision in its text.")
            }
            ApiMember("name") {
                Text("The provision, as a change of it names it. For example, ")
                Mono("article 6 paragraph 2")
                Text(". Null if no change names it.")
            }
            ApiMember("changes") {
                HistoryProvisionChanges()
            }
            ApiMember("deletedBy") {
                Text(
                    "For a deleted provision that the text keeps: each act that deleted it, where Cellar" +
                        " has no change of that act at it, newest first. The tag of the kept deletion names" +
                        " the act. Each has ",
                )
                Mono("act")
                Text(", ")
                Mono("appliesFrom")
                Text(", ")
                Mono("state")
                Text(" and ")
                Mono("applying")
                Text(
                    ", as a change has them. The day is from the change of the act at the provision that" +
                        " holds the deleted provision. Empty for each other provision.",
                )
            }
            ApiMember("tagged") {
                Text("Each act that the text tags the provision with, and that has no change in ")
                Mono("changes")
                Text(", newest first. The data does not say what it did. Each has the members of a deletion.")
            }
            ApiMember("integrating") {
                Text("The date of the first version with each amending act of the history, in their order.")
            }
        }
    }

    /** Writes the members of each change to the provision. */
    @Composable
    private fun HistoryProvisionChanges() {
        P { Text("Each change that Cellar annotates at the provision, newest act first. Each has:") }
        ApiMembers {
            ApiMember("act") {
                Text("How the act that made it is cited and where it was published, with the members of ")
                Mono("act")
                Text(" above.")
            }
            ApiMember("place, location, role, from, until") { Text("As the members of a change of an amending act.") }
            ApiMember("appliesFrom, state") { Text("As the members of a change of an amending act.") }
            ApiMember("applying") {
                Text("When its act applies, as the member of an amending act in the history on a day.")
            }
        }
    }
}
