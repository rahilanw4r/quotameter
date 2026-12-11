pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "QuotaMeter"
include(":app", ":core:designsystem", ":core:data", ":core:network", ":core:security", ":feature:dashboard", ":provider:fake", ":provider:claude", ":provider:chatgpt")
