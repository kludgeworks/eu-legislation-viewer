// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExampleCard
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiExamples
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Ul

@Composable
internal fun HistoryProvision(examples: ApiExamples) {
    ApiAspect("The history of one provision on a day")
    P {
        Prose(
            """
            The acts that changed one provision of the text of the day, each with the state of its change on the day. It
            links to the history on the day, `up`. It gives each fact that the history of the provision on the Read page
            shows. The path of the provision is one of these:
            """,
        )
    }
    HistoryProvisionPaths()
    P { Prose("A path that the text of the day does not have answers 404. A text that is not prepared answers 404.") }
    HistoryProvisionMembers()
    ApiExampleCard(examples.of("act/history-provision"))
}

@Composable
private fun HistoryProvisionPaths() {
    Ul {
        Li {
            Prose("The eId of a provision of the text. For example, `art_6/par_2`.")
        }
        Li {
            Prose(
                """
                `deleted/` and the eId of a deleted provision that the text keeps. For example, `deleted/anx/pnt_6.1.3`.
                The text can also have a provision with the same eId that an act inserted after the deletion. Each of
                the two has its own history, and a change is not in the two histories.
                """,
            )
        }
        Li {
            Prose("`title`: the title of the act.")
        }
    }
}

@Composable
private fun HistoryProvisionMembers() {
    ApiMembers {
        ApiMember("day") { Prose("The day asked.") }
        ApiMember("provision") { Prose("The path of the provision.") }
        ApiMember("text") { Prose("The date of the version that has the provision in its text.") }
        ApiMember("name") {
            Prose(
                """
                The provision, as a change of it names it. For example, `article 6 paragraph 2`. Null if no change names
                it.
                """,
            )
        }
        ApiMember("changes") { HistoryProvisionChanges() }
        ApiMember("deletedBy") {
            Prose(
                """
                For a deleted provision that the text keeps: each act that deleted it, where Cellar has no change of
                that act at it, newest first. The tag of the kept deletion names the act. Each has `act`, `appliesFrom`,
                `state` and `applying`, as a change has them. The day is from the change of the act at the provision
                that holds the deleted provision. Empty for each other provision.
                """,
            )
        }
        ApiMember("tagged") {
            Prose(
                """
                Each act that the text tags the provision with, and that has no change in `changes`, newest first. The
                data does not say what it did. Each has the members of a deletion.
                """,
            )
        }
        ApiMember("integrating") {
            Prose("The date of the first version with each amending act of the history, in their order.")
        }
    }
}

@Composable
private fun HistoryProvisionChanges() {
    P { Prose("Each change that Cellar annotates at the provision, newest act first. Each has:") }
    ApiMembers {
        ApiMember("act") {
            Prose("How the act that made it is cited and where it was published, with the members of `act` above.")
        }
        ApiMember("place, location, role, from, until") {
            Prose("As the members of a change of an amending act.")
        }
        ApiMember("appliesFrom, state") { Prose("As the members of a change of an amending act.") }
        ApiMember("applying") {
            Prose("When its act applies, as the member of an amending act in the history on a day.")
        }
    }
}
