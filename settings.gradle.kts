pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
        maven("https://jitpack.io")
    }
    resolutionStrategy {
        eachPlugin {
            // JitPack has no plugin markers, so the plugin id is pointed at its artifact here.
            if (requested.id.id == "io.aravind9643.android-app") {
                useModule("com.github.aravind9643.android-core:gradle-plugin:${requested.version}")
            }
        }
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        maven("https://jitpack.io")
    }
    versionCatalogs {
        create("core") { from("com.github.aravind9643.android-core:catalog:1.1.0") }
    }
}

rootProject.name = "TeleDrive"
include(":app")
