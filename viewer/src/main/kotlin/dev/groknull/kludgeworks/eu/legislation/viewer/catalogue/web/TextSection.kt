// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValue
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValues
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Mono
import org.jetbrains.compose.web.dom.A
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

/** Describes the text of a version in one language, its parts and its links. */
@Composable
internal fun TextSection() {
    P {
        Text("The text of a version in one language. Its JSON Schema is ")
        A("/api/schemas/v1/text.schema.json", { classes("mono") }) { Text("text.schema.json") }
        Text(".")
    }
    P {
        Text("The viewer makes a text the first time that someone asks for it. Until the text is ready, the answer is ")
        Mono("202 Accepted")
        Text(". See ")
        A("#waiting") { Text("Waiting") }
        Text(". If the viewer cannot make the text, the answer is the problem ")
        A("#text-failed", { classes("mono") }) { Text("text-failed") }
        Text(".")
    }
    ApiAspect("Members")
    TextMembers()
    ApiAspect("Links")
    TextLinks()
    ApiAspect("Blocks")
    TextBlocks()
    ApiAspect("Running text")
    RunningText()
}

/** Writes the members of the text and describes its parts. */
@Composable
private fun TextMembers() {
    ApiMembers {
        ApiMember("version") {
            Text("Where the version is in the versions: ")
            Mono("oj")
            Text(", or its date.")
        }
        ApiMember("celex") { Text("The CELEX number of the document that holds the text.") }
        ApiMember("language") {
            Text("The language, by the EU's code. For example, ")
            Mono("eng")
            Text(".")
        }
        ApiMember("text") {
            Text("The text, in its parts, as the Official Journal prints it: ")
            Mono("title")
            Text(", ")
            Mono("preamble")
            Text(", ")
            Mono("body")
            Text(", ")
            Mono("conclusions")
            Text(", ")
            Mono("annexes")
            Text(" and ")
            Mono("footnotes")
            Text(". A part that the text does not have is not in the answer. ")
            Mono("title")
            Text(" is running text. ")
            Mono("footnotes")
            Text(" is a list of footnotes, each with its ")
            Mono("eId")
            Text(", its ")
            Mono("marker")
            Text(" and its blocks. Each other part is a list of blocks.")
        }
    }
}

/** Writes the links of the text. */
@Composable
private fun TextLinks() {
    ApiMembers {
        ApiMember("up") { Text("The version.") }
        ApiMember("alternate") {
            Text("The text in each other language of the version. The ")
            Mono("hreflang")
            Text(" of the link gives the language.")
        }
        ApiMember("av:outline") {
            Text("The ")
            A("#outline") { Text("outline") }
            Text(" of the text.")
        }
        ApiMember("av:occurrence") {
            Text("A ")
            A("#occurrence") { Text("occurrence") }
            Text(" of the text, by its eId. A template with one variable, ")
            Mono("eId")
            Text(". For example, ")
            Mono("art_3")
            Text(" or ")
            Mono("anx/pnt_1.2")
            Text(".")
        }
        ApiMember("av:preparation") {
            Text("The ")
            A("#preparation") { Text("preparation") }
            Text(" of the texts of the act in the language.")
        }
        ApiMember("describedby") { Text("The JSON Schema of the answer.") }
    }
}

/** Writes the kinds of blocks and describes the tags of a changed block. */
@Composable
private fun TextBlocks() {
    P {
        Text("The ")
        Mono("type")
        Text(" of a block tells what it is:")
    }
    ApiMembers {
        ApiMember("text") { Text("A paragraph of running text.") }
        ApiMember("occurrence") {
            Text("An article, a paragraph, a point, an annex and so on. It has an ")
            Mono("eId")
            Text(", a ")
            Mono("kind")
            Text(", and its blocks in ")
            Mono("content")
            Text(". It can have a ")
            Mono("num")
            Text(", a ")
            Mono("heading")
            Text(" and a ")
            Mono("subheading")
            Text(". The list of values of ")
            Mono("kind")
            Text(" can become longer.")
        }
        ApiMember("table") {
            Text("A table, in ")
            Mono("rows")
            Text(" of ")
            Mono("cells")
            Text(". A cell holds blocks, because a cell can hold occurrences.")
        }
        ApiMember("figure") { Text("An image, by the name of its file.") }
        ApiMember("quotation") {
            Text("Text that an amending act quotes. It is not law of the act that quotes it.")
        }
        ApiMember("keptDeletion") {
            Text(
                "A kept deletion: blocks that an act deleted, which the consolidated version continues to show" +
                    " with the tag of that act. They are not in force.",
            )
        }
    }
    P {
        Text("A block that a consolidation changed has ")
        Mono("tags")
        Text(": for each tag, the amending act, by its CELEX number, and what it did.")
    }
}

/** Describes plain text and HTML in running text. */
@Composable
private fun RunningText() {
    P {
        Text("Running text has two forms. ")
        Mono("text")
        Text(" is plain text. It does not have the markers of footnotes or the words that an amendment deleted. ")
        Mono("html")
        Text(" is HTML with only these elements:")
    }
    RunningTextElements()
}

/** Lists the HTML elements that running text can contain. */
@Composable
private fun RunningTextElements() {
    ApiValues {
        ApiValue { RunningTextTypefaceElements() }
        ApiValue {
            Mono("time")
            Text(", with ")
            Mono("datetime")
            Text(", for a date.")
        }
        ApiValue {
            Mono("cite")
            Text(" for a reference to the Official Journal, and ")
            Mono("a")
            Text(" for a link. The marker of a footnote links to ")
            Mono("#")
            Text(" and the footnote's ")
            Mono("eId")
            Text(".")
        }
        ApiValue {
            Mono("span")
            Text(" with ")
            Mono("data-act")
            Text(" and ")
            Mono("data-modification")
            Text(" for words that an amending act changed, and ")
            Mono("s")
            Text(" with them for words that it deleted.")
        }
        ApiValue {
            Mono("ins")
            Text(" and ")
            Mono("del")
            Text(" for the words of the edits of a comparison.")
        }
        ApiValue {
            Mono("br")
            Text(", ")
            Mono("span")
            Text(" with ")
            Mono("lang")
            Text(", ")
            Mono("img")
            Text(", and ")
            Mono("math")
            Text(" in MathML.")
        }
    }
}

/** Lists the elements that control how running text looks. */
@Composable
private fun RunningTextTypefaceElements() {
    Mono("b")
    Text(", ")
    Mono("i")
    Text(", ")
    Mono("u")
    Text(", ")
    Mono("s")
    Text(", ")
    Mono("sup")
    Text(", ")
    Mono("sub")
    Text(", and ")
    Mono("span")
    Text(" with a ")
    Mono("class")
    Text(", for typefaces.")
}
