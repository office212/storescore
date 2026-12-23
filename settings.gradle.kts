pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google(); mavenCentral()
        // What the Kotlin plugin fetches to build for the browser. It would add these by itself, which FAIL_ON_PROJECT_REPOS forbids.
        fun tool(url: String, pattern: String, group: String) = exclusiveContent {
            forRepository { ivy(url) { patternLayout { artifact(pattern) }; metadataSources { artifact() } } }
            filter { includeGroup(group) }
        }
        tool("https://nodejs.org/dist", "v[revision]/[artifact](-v[revision]-[classifier]).[ext]", "org.nodejs")
        tool("https://github.com/WebAssembly/binaryen/releases/download", "version_[revision]/[module]-version_[revision]-[classifier].[ext]", "com.github.webassembly")
        // Dates for the calendar of Compose. A single file, so the page does without a package manager.
        tool("https://registry.npmjs.org", "@[organisation]/[module]/-/[module]-[revision].[ext]", "js-joda")
        tool("https://github.com/yarnpkg/yarn/releases/download", "v[revision]/[artifact](-v[revision]).[ext]", "com.yarnpkg")
    }
}
rootProject.name = "StoreScore"
include(":engine", ":app", ":desktop", ":web:core", ":web:player", ":web:ui")
