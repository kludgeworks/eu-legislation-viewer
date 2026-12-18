// SPDX-License-Identifier: MIT
package dev.groknull.kludgeworks.eu.legislation.viewer.site

import org.jetbrains.compose.web.attributes.AttrsScope

public fun AttrsScope<*>.hxGet(url: String) {
    attr("hx-get", url)
}

public fun AttrsScope<*>.hxTrigger(trigger: String) {
    attr("hx-trigger", trigger)
}

public fun AttrsScope<*>.hxVals(json: String) {
    attr("hx-vals", json)
}

public fun AttrsScope<*>.sseConnect(url: String) {
    attr("hx-sse:connect", url)
}

public fun AttrsScope<*>.sseClose(event: String) {
    attr("hx-sse:close", event)
}
