// Interface JavaFX: chama só os casos de uso do módulo aplicacao (o JavaFX entra com a primeira tela).
plugins {
    id("damiq.java")
}

dependencies {
    implementation(project(":aplicacao"))
}
