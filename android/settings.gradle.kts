pluginManagement {
    repositories {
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

rootProject.name = "ParcelFinder"
include(":app")

// 可选第二端侧引擎：集成官方 ppocr-sdk 后，用 -PincludePaddle=true 构建即可启用
val includePaddle = providers.gradleProperty("includePaddle").orNull?.toBoolean() ?: false
if (includePaddle) {
    include(":ppocr-sdk")
}
