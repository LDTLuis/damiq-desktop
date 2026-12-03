// Interface JavaFX: chama só os casos de uso do módulo aplicacao.
plugins {
    id("damiq.java")
    alias(libs.plugins.javafx)
}

javafx {
    version = libs.versions.javafx.get()
    modules("javafx.controls", "javafx.fxml")
}

dependencies {
    implementation(project(":aplicacao"))
    implementation(libs.slf4j.api)
}
