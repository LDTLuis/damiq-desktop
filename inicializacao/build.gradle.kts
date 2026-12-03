// Montagem do aplicativo: Spring Context que conhece todos os módulos.
plugins {
    id("damiq.java")
    application
    // a inicializacao monta os controladores e abre a janela; o plugin escolhe os jars do JavaFX da plataforma
    alias(libs.plugins.javafx)
}

javafx {
    version = libs.versions.javafx.get()
    modules("javafx.controls", "javafx.fxml")
}

dependencies {
    implementation(project(":dominio"))
    implementation(project(":aplicacao"))
    implementation(project(":infraestrutura"))
    implementation(project(":ui"))

    implementation(libs.spring.context)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.logback.classic)
    runtimeOnly(libs.log4j.to.slf4j)
}

application {
    mainClass = "br.com.damiq.desktop.inicializacao.DamiqDesktop"
}

tasks.named<JavaExec>("run") {
    // o motor é procurado em .motor, na raiz do repositório
    workingDir = rootDir
}
