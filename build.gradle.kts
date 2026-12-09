plugins {
    kotlin("jvm") version "2.0.21"
    application
}

group = "app.lumen"
version = "1.0.0"

dependencies {
    // Cámara web (se carga por reflexión: si falta, la cámara se desactiva sin romper nada)
    implementation("com.github.sarxos:webcam-capture:0.3.12")
    runtimeOnly("org.slf4j:slf4j-nop:1.7.36")
}

application {
    mainClass.set("app.lumen.MainKt")
    applicationName = "Lumen"
}

// Las pruebas son programas autónomos (sin JUnit) para no depender de más descargas.
val testClasspath = sourceSets.test.get().runtimeClasspath

tasks.register<JavaExec>("selfTest") {
    group = "verification"
    description = "Pruebas del cerebro, sensores, persistencia y red local"
    classpath = testClasspath
    mainClass.set("SelfTestKt")
    jvmArgs("-Djava.awt.headless=true", "-Dfile.encoding=UTF-8")
    dependsOn("testClasses")
}

tasks.register<JavaExec>("guiTest") {
    group = "verification"
    description = "Prueba de la ventana real con ratón simulado (necesita escritorio; en Linux, xvfb-run)"
    classpath = testClasspath
    mainClass.set("GuiTestKt")
    args(layout.buildDirectory.dir("gui-test").get().asFile.absolutePath)
    dependsOn("testClasses")
}

tasks.register<JavaExec>("previewSheet") {
    group = "verification"
    description = "Genera build/emotions.png con las 11 emociones"
    classpath = testClasspath
    mainClass.set("PreviewKt")
    args(layout.buildDirectory.file("emotions.png").get().asFile.absolutePath)
    dependsOn("testClasses")
}

tasks.register<JavaExec>("makeIcon") {
    group = "build"
    description = "Genera packaging/lumen.ico"
    classpath = testClasspath
    mainClass.set("IconMakerKt")
    args(layout.projectDirectory.file("packaging/lumen.ico").asFile.absolutePath)
    jvmArgs("-Djava.awt.headless=true")
    dependsOn("testClasses")
}

tasks.test {
    // No hay pruebas JUnit; se usan las tareas selfTest y guiTest.
    enabled = false
}

tasks.jar { archiveFileName.set("Lumen.jar") }
