# Estructura Detallada del Proyecto — PaviAlerta (NotifyEduMe)

> **Proyecto:** PaviAlerta — Sistema de alertas tempranas y proyección del rendimiento académico
> **Paquete:** `com.example.pavialerta` / **applicationId:** `com.example.pavialerta`
> **Nombre del proyecto (Gradle):** `PaviAlerta`
> **Contexto:** Android Studio (Kotlin, vistas XML, base de datos SQLite nativa)

---

## 1. Información general del proyecto

| Parámetro | Valor |
|---|---|
| Language (plugin Kotlin) | Kotlin (plugin de Android) |
| Namespace / applicationId | `com.example.pavialerta` |
| compileSdk / targetSdk / minSdk | 37 / 37 / 23 |
| versionCode / versionName | 1 / "1.0" |
| Java version | 11 |
| Base de datos | SQLite (`SQLiteOpenHelper`) — `pavialerta.db`, versión 4 |
| Autenticación | `SharedPreferences` (`pavi_alerta`) + usuarios en BD (`usuarios` con rol: `administrador`, `docente`, `representante`) |
| UI | XML views + componentes Android (AppCompat, Material) + gráfico personalizado (`TrendLineView`) |

---

## 2. Árbol de directorios (excluyendo carpetas de build/cache)

```text
proyectos android studio/
├── .gradle/
├── .idea/
├── .kotlin/
├── app/
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/
│       │   │   └── com/
│       │   │       └── example/
│       │   │           └── pavialerta/
│       │   │               ├── MainActivity.kt
│       │   │               ├── LoginActivity.kt
│       │   │               ├── RegistroActivity.kt
│       │   │               ├── ConsultaActivity.kt
│       │   │               ├── CalificacionActivity.kt
│       │   │               ├── AsistenciaActivity.kt
│       │   │               ├── TareaActivity.kt
│       │   │               ├── DashboardDocenteActivity.kt
│       │   │               ├── DBHelper.kt
│       │   │               ├── Registro.kt
│       │   │               ├── Usuario.kt
│       │   │               ├── Calificacion.kt
│       │   │               ├── Tarea.kt
│       │   │               ├── Asistencia.kt
│       │   │               ├── Alerta.kt
│       │   │               ├── ProyeccionAcademica.kt
│       │   │               └── FechaPickerFragment.kt
│       │   └── res/
│       │       ├── drawable/            (ic_launcher_background, ic_hamburguesa, imágenes PNG)
│       │       ├── drawable-v24/        (ic_launcher_foreground)
│       │       ├── layout/              (activity_main, activity_login, activity_registro, activity_consulta, activity_calificacion, activity_asistencia, activity_tarea, activity_dashboard_docente, list_item_estudiante_riesgo)
│       │       ├── mipmap-*/            (ic_launcher, ic_launcher_round)
│       │       ├── values/              (strings.xml, colors.xml, themes.xml, values-night/themes.xml)
│       │       └── xml/                 (data_extraction_rules.xml, backup_rules.xml)
│       ├── test/
│       │   └── java/com/example/pavialerta/ExampleUnitTest.kt
│       └── androidTest/
│           └── java/com/example/pavialerta/ExampleInstrumentedTest.kt
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   ├── gradle-daemon-jvm.properties
│   └── wrapper/gradle-wrapper.properties
├── gradle.properties
├── local.properties
├── gradlew / gradlew.bat
├── .gitignore
├── logos _ imagenes/
│   ├── Imagen de ChatGPT 31 oct 2026, 09_51_54.png
│   ├── Imagen de ChatGPT 31 oct 2026, 09_53_38.png
│   └── logotipo-de-instagram.png
└── planes-para-requerimientos/
    ├── requerimientos_del_proyecto_notifyedume_pavialerta.md
    ├── plan-requerimiento-sqlite.md
    ├── estructura_del_proyecto_pavialerta.md
    └── plan_trabajo_requerimientos_pavialerta.md
```

---

## 3. Archivos de configuración clave

| Archivo | Descripción |
|---|---|
| `settings.gradle.kts` | Configura `rootProject.name = "PaviAlerta"`, incluye `:app`; repos: google, mavenCentral, jitpack |
| `build.gradle.kts` (raíz) | Plugins de build de módulo |
| `app/build.gradle.kts` | AGP `9.4.1`, compileSdk 37, minSdk 23, targetSdk 37, Java 11; dependencias UI (AppCompat, Material, ConstraintLayout, Core KTX, Activity KTX, MPAndroidChart) |
| `gradle/libs.versions.toml` | Catálogo de versiones (agp 9.4.1, appcompat 1.8.0, material 1.14.0, mpandroidchart 3.1.0, etc.) |
| `gradle/wrapper/gradle-wrapper.properties` | Wrapper de Gradle |

**Dependencias actuales del módulo `app`:**

```kotlin
implementation(libs.androidx.activity.ktx)
implementation(libs.androidx.appcompat)
implementation(libs.androidx.constraintlayout)
implementation(libs.androidx.core.ktx)
implementation(libs.material)
implementation(libs.mpandroidchart)
testImplementation(libs.junit)
androidTestImplementation(libs.androidx.espresso.core)
androidTestImplementation(libs.androidx.junit)
```

---

## 4. Componentes de la aplicación (paquete `com.example.pavialerta`)

### 4.1 Actividades

| Archivo | Tipo | Responsabilidad actual |
|---|---|---|
| `MainActivity.kt` | Activity | Menú principal (hamburguesa). Opciones: *Dashboard Docente*, *Registro de Calificaciones*, *Registro de Asistencia*, *Registro de Tareas*, *Consultar registros*, *Cerrar sesión*. Filtra por rol. |
| `LoginActivity.kt` | Activity | Inicio de sesión contra BD (`usuarios`) con retorno del rol. CheckBox *mantener sesión*. |
| `RegistroActivity.kt` | Activity | Registro de estudiante (persona). Valida y guarda en tabla `estudiantes`. Incluye: registrar, consultar, borrar, cancelar. |
| `ConsultaActivity.kt` | Activity | Búsqueda de estudiante por cédula, rellena formulario, permite actualizar y eliminar. |
| `CalificacionActivity.kt` | Activity | Registro de calificación: estudiante, materia, parcial, tipo de evaluación, calificación, fecha. Incluye: guardar y eliminar. |
| `AsistenciaActivity.kt` | Activity | Registro de asistencia: fecha (DatePicker), estudiante, condición (Presente / Ausente justificado / Ausente no justificado). |
| `TareaActivity.kt` | Activity | Registro de tareas: estudiante, materia, descripción, estado (entregada/pendiente/atrasada), fecha entrega, calificación. Incluye: guardar y eliminar. |
| `DashboardDocenteActivity.kt` | Activity | Dashboard: spinner de estudiantes, gráfico de tendencia (`TrendLineView`), lista de estudiantes en riesgo. |

### 4.2 Clases auxiliares y componentes

| Archivo | Tipo | Responsabilidad |
|---|---|---|
| `DBHelper.kt` | `SQLiteOpenHelper` | BD `pavialerta.db` v4. Tablas: `usuarios`, `estudiantes`, `cursos`, `materias`, `calificaciones`, `asistencias`, `tareas`, `alertas`. CRUD: usuarios/login, estudiantes, calificaciones, asistencias, tareas, alertas. |
| `Registro.kt` | Data class | Modelo de datos de estudiante (`estudiantes`). |
| `Usuario.kt` | Data class | Modelo de usuario con rol. |
| `Calificacion.kt` | Data class | Modelo de calificación (estudiante, materia, parcial, tipo, nota, fecha). |
| `Tarea.kt` | Data class | Modelo de tarea (estudiante, materia, descripción, estado, fecha entrega, calificación). |
| `Asistencia.kt` | Data class | Modelo de asistencia (estudiante, fecha, presente, justificada). |
| `Alerta.kt` | Data class | Modelo de alerta (estudiante, materia, nivel, proyectado, mensaje, fecha, leida). |
| `ProyeccionAcademica.kt` | Object | Motor de proyección: promedio final, promedio actual, clasificación de riesgo, materias en riesgo, recomendaciones, alertas. |
| `TrendLineView.kt` | View | Gráfico de línea personalizado (Canvas) para tendencia de calificaciones. |
| `FechaPickerFragment.kt` | DialogFragment | Selección de fecha de nacimiento vía `DatePickerDialog`; implementa `FechaSeleccionadaListener`. |

### 4.3 Registro en el `AndroidManifest.xml`

Actividades registradas:

```xml
<activity android:name=".RegistroActivity" android:exported="false" />
<activity android:name=".CalificacionActivity" android:exported="false" />
<activity android:name=".AsistenciaActivity" android:exported="false" />
<activity android:name=".TareaActivity" android:exported="false" />
<activity android:name=".DashboardDocenteActivity" android:exported="false" />
<activity android:name=".LoginActivity" android:exported="false" />
<activity android:name=".ConsultaActivity" android:exported="false" />
<activity android:name=".MainActivity" android:exported="true"
    android:windowSoftInputMode="adjustResize">
    <intent-filter>
        <action android:name="android.intent.action.MAIN" />
        <category android:name="android.intent.category.LAUNCHER" />
    </intent-filter>
</activity>
```

---

## 5. Estado actual de implementación vs. requerimientos PaviAlerta

| Área del requerimiento | Estado en el código actual |
|---|---|
| Registro e inicio de sesión con roles y permisos diferenciados | ✅ Implementado (usuarios en BD + roles). |
| Carga de estudiantes, cursos, materias y vínculos representante-estudiante | 🟨 Parcial (estudiantes/cursos/materias creados; vínculos pendientes). |
| Importación masiva Excel/CSV | ⬜ No implementada. |
| Registro de calificaciones, asistencia e inasistencias | ✅ Implementado (insertar + consultar; actualizar/eliminar en calificaciones y tareas). |
| Tareas (entregada / pendiente / atrasada) | ✅ Implementado (insertar + eliminar; actualizar pendiente). |
| Proyección de rendimiento y recomendaciones | ✅ Implementado (motor `ProyeccionAcademica`). |
| Motor de alertas / clasificación de riesgo | ✅ Implementado (modelo `Alerta` + generación). |
| Dashboard docente (lista + gráfico tendencia) | ✅ Implementado. |
| Vista del representante | ⬜ Pendiente (requiere vínculos). |
| Notificaciones (correo + in-app) | ⬜ Pendiente. |
| Reportes PDF | ⬜ Pendiente. |

**Conclusión:** El proyecto contiene la base funcional del módulo de captura de datos académicos (registro de estudiantes, calificaciones, asistencias y tareas), el motor de proyección y el dashboard del docente, además del login con roles.

---

## 6. Otros artefactos relevantes

- **Documentos:** `planes-para-requerimientos/requerimientos_del_proyecto_notifyedume_pavialerta.md`, `planes-para-requerimientos/plan-requerimiento-sqlite.md`, `planes-para-requerimientos/estructura_del_proyecto_pavialerta.md`, `planes-para-requerimientos/plan_trabajo_requerimientos_pavialerta.md`.
- **Recursos:** `app/src/main/res/values/strings.xml` (textos en español), `colors.xml`, `themes.xml`, layouts en `res/layout/`, iconos y logos en `res/drawable/` y `res/mipmap-*/`.
- **Pruebas:** `ExampleUnitTest.kt` y `ExampleInstrumentedTest.kt` (solo ejemplos del template).

---

**Fin del documento de estructura.**
