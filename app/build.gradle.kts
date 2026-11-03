import groovy.json.JsonSlurper

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.soporteit.checklist"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.soporteit.checklist"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Firma con la clave de debug para poder instalar el APK de release
            // directamente en el móvil sin configurar un keystore propio.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

/**
 * Valida assets/manuales.json antes de cada compilación: ids repetidos,
 * siguientePasoId que apuntan a pasos inexistentes y decisiones mal formadas.
 * Si algo falla, la compilación se detiene con la lista de errores.
 * (El test ManualesJsonValidacionTest hace la misma comprobación con el parser real.)
 */
val validarManuales by tasks.registering {
    group = "verification"
    description = "Valida la estructura y referencias de assets/manuales.json"
    val fichero = layout.projectDirectory.file("src/main/assets/manuales.json")
    inputs.file(fichero)
    doLast {
        val raiz = JsonSlurper().parse(fichero.asFile) as Map<*, *>
        val errores = mutableListOf<String>()
        val manuales = raiz["manuales"] as? List<*> ?: emptyList<Any>()
        if (manuales.isEmpty()) errores += "No hay manuales definidos"
        val idsManual = mutableSetOf<String>()
        manuales.forEach { m ->
            val manual = m as Map<*, *>
            val idManual = manual["id"] as? String ?: "?"
            if (!idsManual.add(idManual)) errores += "Manual con id repetido: '$idManual'"
            val pasos = manual["pasos"] as? List<*> ?: emptyList<Any>()
            if (pasos.isEmpty()) errores += "[$idManual] no tiene pasos"
            val ids = mutableSetOf<String>()
            pasos.forEach { p ->
                val id = (p as Map<*, *>)["id"] as? String
                if (id.isNullOrBlank()) errores += "[$idManual] hay un paso sin id"
                else if (id == "fin") errores += "[$idManual] 'fin' es un id reservado"
                else if (!ids.add(id)) errores += "[$idManual] id de paso repetido: '$id'"
            }
            fun comprobar(origen: String, destino: Any?) {
                if (destino is String && destino != "fin" && destino !in ids) {
                    errores += "[$idManual] '$origen' apunta a '$destino', que no existe"
                }
            }
            pasos.forEach { p ->
                val paso = p as Map<*, *>
                val id = paso["id"] as? String ?: "?"
                comprobar(id, paso["siguientePasoId"])
                val opciones = paso["opciones"] as? List<*> ?: emptyList<Any>()
                when (paso["tipo"]) {
                    "decision" -> {
                        if (opciones.size < 2) errores += "[$idManual] la decisión '$id' necesita al menos 2 opciones"
                        opciones.forEach { o ->
                            val opcion = o as Map<*, *>
                            if (opcion["siguientePasoId"] == null) {
                                errores += "[$idManual] una opción de '$id' no tiene siguientePasoId"
                            }
                            comprobar("$id › ${opcion["texto"]}", opcion["siguientePasoId"])
                        }
                    }
                    "accion" -> if (opciones.isNotEmpty()) errores += "[$idManual] la acción '$id' no debe tener opciones"
                    else -> errores += "[$idManual] el paso '$id' tiene un tipo no válido: '${paso["tipo"]}'"
                }
            }
        }
        if (errores.isNotEmpty()) {
            throw GradleException("manuales.json no es válido:\n - " + errores.joinToString("\n - "))
        }
        logger.lifecycle("manuales.json válido (${manuales.size} manuales)")
    }
}

tasks.named("preBuild") { dependsOn(validarManuales) }
