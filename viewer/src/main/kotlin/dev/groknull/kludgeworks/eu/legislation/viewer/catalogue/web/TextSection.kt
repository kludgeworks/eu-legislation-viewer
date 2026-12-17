// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.catalogue.web

import androidx.compose.runtime.Composable
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiAspect
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMember
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiMembers
import dev.groknull.kludgeworks.eu.legislation.viewer.site.ApiValues
import dev.groknull.kludgeworks.eu.legislation.viewer.site.Prose
import org.jetbrains.compose.web.dom.Li
import org.jetbrains.compose.web.dom.P

/** Describes the text of a version in one language, its parts and its links. */
@Composable
internal fun TextSection() {
    P {
        Prose(
            """
            The text of a version in one language. Its JSON Schema is
            [`text.schema.json`](/api/schemas/v1/text.schema.json).
            """,
        )
    }
    P {
        Prose(
            """
            The viewer makes a text the first time that someone asks for it. Until the text is ready, the answer is
            `202 Accepted`. See [Waiting](#waiting). If the viewer cannot make the text, the answer is the problem
            [`text-failed`](#text-failed).
            """,
        )
    }
    TextMembers()
    TextLinks()
    TextBlocks()
    RunningText()
}

/** Writes the members of the text and describes its parts. */
@Composable
private fun TextMembers() {
    ApiAspect("Members")
    ApiMembers {
        ApiMember("version") { Prose("Where the version is in the versions: `oj`, or its date.") }
        ApiMember("celex") { Prose("The CELEX number of the document that holds the text.") }
        ApiMember("language") { Prose("The language, by the EU's code. For example, `eng`.") }
        ApiMember("text") {
            Prose(
                """
                The text, in its parts, as the Official Journal prints it: `title`, `preamble`, `body`, `conclusions`,
                `annexes` and `footnotes`. A part that the text does not have is not in the answer. `title` is running
                text. `footnotes` is a list of footnotes, each with its `eId`, its `marker` and its blocks. Each other
                part is a list of blocks.
                """,
            )
        }
    }
}

/** Writes the links of the text. */
@Composable
private fun TextLinks() {
    ApiAspect("Links")
    ApiMembers {
        ApiMember("up") { Prose("The version.") }
        ApiMember("alternate") {
            Prose("The text in each other language of the version. The `hreflang` of the link gives the language.")
        }
        ApiMember("av:outline") { Prose("The [outline](#outline) of the text.") }
        ApiMember("av:occurrence") {
            Prose(
                """
                A [occurrence](#occurrence) of the text, by its eId. A template with one variable, `eId`. For example,
                `art_3` or `anx/pnt_1.2`.
                """,
            )
        }
        ApiMember("av:preparation") {
            Prose("The [preparation](#preparation) of the texts of the act in the language.")
        }
        ApiMember("describedby") { Prose("The JSON Schema of the answer.") }
    }
}

/** Writes the kinds of blocks and describes the tags of a changed block. */
@Composable
private fun TextBlocks() {
    ApiAspect("Blocks")
    P { Prose("The `type` of a block tells what it is:") }
    ApiMembers {
        ApiMember("text") { Prose("A paragraph of running text.") }
        ApiMember("occurrence") {
            Prose(
                """
                An article, a paragraph, a point, an annex and so on. It has an `eId`, a `kind`, and its blocks in
                `content`. It can have a `num`, a `heading` and a `subheading`. The list of values of `kind` can become
                longer.
                """,
            )
        }
        ApiMember("table") {
            Prose("A table, in `rows` of `cells`. A cell holds blocks, because a cell can hold occurrences.")
        }
        ApiMember("figure") { Prose("An image, by the name of its file.") }
        ApiMember("quotation") {
            Prose("Text that an amending act quotes. It is not law of the act that quotes it.")
        }
        ApiMember("keptDeletion") {
            Prose(
                """
                A kept deletion: blocks that an act deleted, which the consolidated version continues to show with the
                tag of that act. They are not in force.
                """,
            )
        }
    }
    P {
        Prose(
            """
            A block that a consolidation changed has `tags`: for each tag, the amending act, by its CELEX number, and
            what it did.
            """,
        )
    }
}

/** Describes plain text and HTML in running text. */
@Composable
private fun RunningText() {
    ApiAspect("Running text")
    P {
        Prose(
            """
            Running text has two forms. `text` is plain text. It does not have the markers of footnotes or the words
            that an amendment deleted. `html` is HTML with only these elements:
            """,
        )
    }
    RunningTextElements()
}

/** Lists the HTML elements that running text can contain. */
@Composable
private fun RunningTextElements() {
    ApiValues {
        Li { RunningTextTypefaceElements() }
        Li { Prose("`time`, with `datetime`, for a date.") }
        Li {
            Prose(
                """
                `cite` for a reference to the Official Journal, and `a` for a link. The marker of a footnote links to
                `#` and the footnote's `eId`.
                """,
            )
        }
        Li {
            Prose(
                """
                `span` with `data-act` and `data-modification` for words that an amending act changed, and `s` with them
                for words that it deleted.
                """,
            )
        }
        Li { Prose("`ins` and `del` for the words of the edits of a comparison.") }
        Li { Prose("`br`, `span` with `lang`, `img`, and `math` in MathML.") }
    }
}

/** Lists the elements that control how running text looks. */
@Composable
private fun RunningTextTypefaceElements() {
    Prose("`b`, `i`, `u`, `s`, `sup`, `sub`, and `span` with a `class`, for typefaces.")
}
