pluginManagement {
    repositories {
        // Aliyun mirror first — dl.google.com often 404s from this network

        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {

        google()
        mavenCentral()
    }
}

rootProject.name = "AiTexty"
include(":app")
