pluginManagement {
    repositories {
        google()
        // Maven Central and the Gradle Plugin Portal are slow or unreachable on
        // some home networks; Aliyun mirrors are checked first, with the
        // official Google repository as the source for AGP and AndroidX.
        maven("https://maven.aliyun.com/repository/gradle-plugin")
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/google")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://maven.aliyun.com/repository/public")
        maven("https://maven.aliyun.com/repository/google")
        mavenCentral()
    }
}

rootProject.name = "QingwenAI"
include(":app")
