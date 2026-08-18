pluginManagement {
    plugins {
        id("org.springframework.boot") version "3.4.1"
        id("io.spring.dependency-management") version "1.1.6"
        kotlin("jvm") version "1.9.23"
        kotlin("plugin.spring") version "1.9.23"
    }
}

rootProject.name = "reddit-clone"

// Define modules
include("gateway")
include("auth-service")
include("community-service")
include("post-service")
include("comment-service")

include("vote-service")
