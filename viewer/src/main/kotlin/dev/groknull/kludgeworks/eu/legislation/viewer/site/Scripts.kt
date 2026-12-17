// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.attributes.ScriptType
import org.jetbrains.compose.web.attributes.src
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.InlineScript
import org.jetbrains.compose.web.dom.Script

/** Writes a classic script at [src] that the browser runs after it reads the document. */
@Composable
internal fun DeferredScript(src: String) {
    Script {
        src(src)
        attr("defer", "")
    }
}

/** Writes a JavaScript module at [src]. */
@Composable
internal fun ModuleScript(src: String) {
    Script {
        type(ScriptType.Module)
        src(src)
    }
}

/** Writes the import map of the page as inline [json]. */
@Composable
internal fun ImportMap(json: String) {
    Script(InlineScript(json)) { type(ScriptType.ImportMap) }
}
