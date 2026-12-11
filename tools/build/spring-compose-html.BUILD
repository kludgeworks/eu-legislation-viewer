# SPDX-License-Identifier: MIT
load("@rules_kotlin//kotlin:core.bzl", "kt_compiler_plugin", "kt_kotlinc_options")
load("@rules_kotlin//kotlin:jvm.bzl", "kt_jvm_library")

package(default_visibility = ["//visibility:public"])

kt_compiler_plugin(
    name = "compose_compiler",
    id = "org.jetbrains.kotlin.compose",
    target_embedded_compiler = True,
    deps = ["@maven//:org_jetbrains_kotlin_kotlin_compose_compiler_plugin_embeddable"],
)

kt_kotlinc_options(
    name = "jvm17_options",
    jvm_target = "17",
)

kt_jvm_library(
    name = "webmvc",
    srcs = glob(["spring-compose-html-webmvc/src/main/kotlin/**/*.kt"]),
    kotlinc_opts = ":jvm17_options",
    plugins = [":compose_compiler"],
    deps = [
        "@maven//:androidx_compose_runtime_runtime_desktop",
        "@maven//:jakarta_servlet_jakarta_servlet_api",
        "@maven//:org_jetbrains_compose_html_eap_html_core_eap_jvm",
        "@maven//:org_springframework_spring_core",
        "@maven//:org_springframework_spring_web",
        "@maven//:org_springframework_spring_webmvc",
    ],
)
