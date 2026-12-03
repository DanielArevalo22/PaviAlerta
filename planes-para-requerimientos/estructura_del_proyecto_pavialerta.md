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
| Base de datos | SQLite (`SQLiteOpenHelper`) — `pavialerta.db`, versión 6 |
| Autenticación | `SharedPreferences` (`pavi_alerta`) + usuarios en BD (`usuarios` con hash PBKDF2 + rol: `administrador`, `docente`, `representante`) + sesión (`Sesion`) + permisos (`Rol` / `Permiso`) |
| UI | XML views + componentes Android (AppCompat, Material) + gráfico personalizado (`TrendLineView`) + importación masiva (Excel/CSV) |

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
│       │   │               ├── MainActivity.kt                 (Activity - LAUNCHER / enrutador)
│       │   │               ├── LoginActivity.kt
│       │   │               ├── RegistroActivity.kt
│       │   │               ├── RegistroCuentaActivity.kt
│       │   │               ├── ConsultaActivity.kt
│       │   │               ├── CalificacionActivity.kt
│       │   │               ├── AsistenciaActivity.kt
│       │   │               ├── TareaActivity.kt
│       │   │               ├── DashboardDocenteActivity.kt
│       │   │               ├── AdminHomeActivity.kt
│       │   │               ├── DocenteHomeActivity.kt
│       │   │               ├── RepresentanteHomeActivity.kt
│       │   │               ├── UsuariosActivity.kt
│       │   │               ├── EstudiantesActivity.kt
│       │   │               ├── CursosActivity.kt
│       │   │               ├── MateriasActivity.kt
│       │   │               ├── VinculosActivity.kt
│       │   │               ├── ImportacionActivity.kt
│       │   │               ├── DBHelper.kt
│       │   │               ├── AcademicoRepository.kt
│       │   │               ├── Registro.kt
│       │   │               ├── RegistroArchivo.kt
│       │   │               ├── Usuario.kt
│       │   │               ├── Calificacion.kt
│       │   │               ├── Tarea.kt
│       │   │               ├── Asistencia.kt
│       │   │               ├── Alerta.kt
│       │   │               ├── ProyeccionAcademica.kt
│       │   │               ├── AnalisisAcademico.kt                 (MODULO 5 - reglas del panel academico / alertas)
│       │   │               ├── Graficos.kt                        (MODULO 5 - graficos MPAndroidChart / tendencia)
│       │   │               ├── NotificadorAlertas.kt             (MODULO 5 - notificaciones y correo)
│       │   │               ├── PanelAcademico.kt                 (MODULO 5 - servicio del panel academico)
│       │   │               ├── PanelInicio.kt                    (MODULO 5 - piezas UI panel de inicio)
│       │   │               ├── PanelUi.kt                       (MODULO 5 - piezas UI panel academico)
│       │   │               ├── ReportePdf.kt                     (MODULO 5 - reporte PDF de seguimiento)
│       │   │               ├── SeguimientoEstudianteActivity.kt  (MODULO 5 - seguimiento del estudiante)
│       │   │               ├── ModelosAcademicos.kt
│       │   │               ├── ImportadorDatos.kt
│       │   │               ├── LectorTabular.kt
│       │   │               ├── Seguridad.kt
│       │   │               ├── Sesion.kt
│       │   │               ├── Rol.kt
│       │   │               ├── Validaciones.kt
│       │   │               ├── UiUtils.kt
│       │   │               ├── TrendLineView.kt
│       │   │               └── FechaPickerFragment.kt
│       │   ├── res/
│       │   │   ├── drawable/            (ic_launcher_background, ic_hamburguesa, ic_volver, copyright.png, instagram.png, imagen_1.png, imagen_3.png)
│       │   │   ├── drawable-v24/        (ic_launcher_foreground)
│       │   │   ├── layout/              (activity_login, activity_registro, activity_registro_cuenta, activity_consulta, activity_calificacion, activity_asistencia, activity_tarea, activity_dashboard_docente, activity_admin_home, activity_docente_home, activity_representante_home, activity_lista_gestion, activity_importacion, dialog_cambiar_clave, dialog_curso, dialog_materia, dialog_restablecer_clave, dialog_usuario, dialog_vinculo, item_estadistica, item_lista_dos_lineas, item_opcion_menu, list_item_estudiante_riesgo)
│       │   │   ├── mipmap-anydpi-v26/  (ic_launcher, ic_launcher_round)
│       │   │   ├── mipmap-hdpi/         (ic_launcher, ic_launcher_round)
│       │   │   ├── mipmap-mdpi/         (ic_launcher, ic_launcher_round)
│       │   │   ├── mipmap-xhdpi/        (ic_launcher, ic_launcher_round)
│       │   │   ├── mipmap-xxhdpi/       (ic_launcher, ic_launcher_round)
│       │   │   ├── mipmap-xxxhdpi/      (ic_launcher, ic_launcher_round)
│       │   │   ├── values/              (strings.xml, colors.xml, themes.xml)
│       │   │   ├── values-night/        (themes.xml)
│       │   │   └── xml/                 (data_extraction_rules.xml, backup_rules.xml)
│       │   ├── keepRules/
│       │   │   └── rules.keep
│       │   ├── test/
│       │   │   └── java/com/example/pavialerta/
│       │   │       ├── ExampleUnitTest.kt
│       │   │       └── Modulo1Test.kt
│       │   └── androidTest/
│       │       └── java/com/example/pavialerta/
│       │           ├── ExampleInstrumentedTest.kt
│       │           └── Modulo1BaseDatosTest.kt
├── build.gradle.kts
├── settings.gradle.kts
├── gradle/
│   ├── gradle-daemon-jvm.properties
│   └── wrapper/gradle-wrapper.properties
├── gradle.properties
├── local.properties
├── gradlew / gradlew.bat
├── .gitignore
├── datos-ejemplo/
│   ├── LEEME.md
│   ├── 1_usuarios.csv
│   ├── 2_cursos.csv
│   ├── 3_materias.csv
│   ├── 4_estudiantes.csv
│   └── 5_vinculos.csv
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

> **Nota:** el árbol excluye `build/`, `bin/`, `obj/` y carpetas de cache (`.gradle/`, `.idea/`, `.kotlin/`).

---

## 3. Archivos de configuración clave

| Archivo | Descripción |
|---|---|
| `settings.gradle.kts` | Configura `rootProject.name = "PaviAlerta"`, incluye `:app`; repos: google, mavenCentral, jitpack |
| `build.gradle.kts` (raíz) | Plugins de build de módulo |
| `app/build.gradle.kts` | AGP `9.4.1`, compileSdk 37, minSdk 23, targetSdk 37, Java 11; dependencias UI (AppCompat, Material, ConstraintLayout, Core KTX, Activity KTX, MPAndroidChart) |
| `gradle/libs.versions.toml` | Catálogo de versiones (agp 9.4.1, appcompat 1.8.0, material 1.14.0, mpandroidchart 3.1.0, etc.) |
| `gradle/wrapper/gradle-wrapper.properties` | Wrapper de Gradle |
| `app/src/main/keepRules/rules.keep` | Reglas de keep para R8 |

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
| `MainActivity.kt` | Activity | Punto de entrada de la aplicación (LAUNCHER). Enruta según la sesión: si hay sesión válida abre la vista de inicio del rol (`Sesion.abrirInicio`), si no, envía al `LoginActivity`. |
| `LoginActivity.kt` | Activity | Inicio de sesión contra la BD (`usuarios`) con hash PBKDF2 (`Seguridad`) vía `AcademicoRepository.autenticar`. Retorna el rol y abre la pantalla de inicio correspondiente. CheckBox *mantener sesión*. Botón *registrarse* → `RegistroCuentaActivity`. Recuperación de clave → gestión de usuarios (admin). |
| `RegistroActivity.kt` | Activity | Registro de estudiante (persona): cédula, nombres, apellidos, edad, nacionalidad, género, estado civil, fecha de nacimiento (vía `FechaPickerFragment`), nivel de inglés (RatingBar). Requiere permiso `GESTIONAR_ESTUDIANTES`. Incluye: registrar, consultar, borrar, cancelar. |
| `RegistroCuentaActivity.kt` | Activity | Registro de cuenta propia con rol (`DOCENTE` o `REPRESENTANTE`); los usuarios con rol `ADMINISTRADOR` solo los crea un administrador (en `UsuariosActivity`). |
| `ConsultaActivity.kt` | Activity | Búsqueda de estudiante por cédula, rellena formulario, permite actualizar y eliminar. Requiere permiso `GESTIONAR_ESTUDIANTES`. |
| `CalificacionActivity.kt` | Activity | Registro de calificación: estudiante, materia, parcial, tipo de evaluación, calificación, fecha. Incluye: guardar y eliminar. Requiere permiso `REGISTRAR_CALIFICACIONES`. |
| `AsistenciaActivity.kt` | Activity | Registro de asistencia: fecha (DatePicker), estudiante, condición (Presente / Ausente justificado / Ausente no justificado). Requiere permiso `REGISTRAR_ASISTENCIA`. |
| `TareaActivity.kt` | Activity | Registro de tareas: estudiante, materia, descripción, estado (entregada/pendiente/atrasada), fecha entrega, calificación. Incluye: guardar y eliminar. Requiere permiso `REGISTRAR_TAREAS`. |
| `DashboardDocenteActivity.kt` | Activity | Dashboard: spinner de estudiantes, gráfico de tendencia (`TrendLineView`), lista de estudiantes en riesgo. Requiere permiso `VER_DASHBOARD_DOCENTE`. |
| `AdminHomeActivity.kt` | Activity | Vista de inicio del rol `ADMINISTRADOR`: resumen institucional y acceso a gestión de usuarios, estudiantes, cursos/materias, vínculos e importación. Requiere permiso `GESTIONAR_USUARIOS`. |
| `DocenteHomeActivity.kt` | Activity | Vista de inicio del rol `DOCENTE`: opciones según las materias asignadas (calificaciones, asistencia, tareas, dashboard, mis estudiantes). Requiere permiso `VER_DASHBOARD_DOCENTE`. |
| `RepresentanteHomeActivity.kt` | Activity | Vista de inicio del rol `REPRESENTANTE`: lista de estudiantes vinculados con resumen académico. Requiere permiso `VER_REPRESENTADOS`. |
| `UsuariosActivity.kt` | Activity | Gestión de usuarios y roles (solo administrador): alta de cuentas de cualquier rol, edición, activación/desactivación, restablecimiento de contraseña y eliminación. Extiende `ListaGestionActivity<Usuario>`. |
| `EstudiantesActivity.kt` | Activity | Gestión de estudiantes: alta, consulta, edición y borrado; filtro por curso. El docente solo ve los estudiantes de sus cursos asignados. Extiende `ListaGestionActivity<Registro>`. |
| `CursosActivity.kt` | Activity | Cursos y matrículas (solo administrador): CRUD de cursos y matrícula de estudiantes en cada curso. Extiende `ListaGestionActivity<Curso>`. |
| `MateriasActivity.kt` | Activity | Materias y asignación docente (solo administrador): CRUD de materias y docente responsable. Extiende `ListaGestionActivity<Materia>`. |
| `VinculosActivity.kt` | Activity | Vínculos representante-estudiante (solo administrador): alta y baja de vínculos. Extiende `ListaGestionActivity<VinculoRepresentante>`. |
| `ImportacionActivity.kt` | Activity | Importación masiva de datos institucionales (Excel `.xlsx` / CSV) vía selector de documentos del sistema (`ActivityResultContracts.OpenDocument`) y generación de plantillas CSV. Requiere permiso `IMPORTAR_DATOS`. |

> **Nota:** las pantallas de gestión (`UsuariosActivity`, `EstudiantesActivity`, `CursosActivity`, `MateriasActivity`, `VinculosActivity`) comparten el comportamiento base definido en la clase abstracta `ListaGestionActivity<T>` (barra con color del rol, buscador, filtro opcional, lista, mensaje de lista vacía y botón de alta).

### 4.2 Clases auxiliares y componentes

| Archivo | Tipo | Responsabilidad |
|---|---|---|
| `DBHelper.kt` | `SQLiteOpenHelper` | BD `pavialerta.db` v6. Tablas: `usuarios`, `estudiantes`, `cursos`, `materias`, `calificaciones`, `asistencias`, `tareas`, `alertas`, `representante_estudiante`. CRUD: usuarios/login, estudiantes, cursos, materias, calificaciones, asistencias, tareas, alertas y vínculos. Incluye *seeding* inicial: administrador (`admin@pavialerta.com`) + usuarios demo (docentes y representantes). |
| `AcademicoRepository.kt` | `class` | API de datos académicos centralizada sobre SQLite local (punto único de acceso para usuarios, cursos, materias, estudiantes, vínculos, métricas y resúmenes). Incluye operaciones en transacción (`enTransaccion`). |
| `Sesion.kt` | `object` | Gestión de sesión: guarda/restaura usuario vía `SharedPreferences` (`pavi_alerta`), control de acceso por permisos (`exigir`) y pantalla de inicio por rol (`pantallaDeInicio`). El rol se relee de la BD para invalidar sesiones de usuarios desactivados. |
| `Seguridad.kt` | `object` | Hash de contraseñas con **PBKDF2WithHmacSHA1** (`pbkdf2$<iteraciones>$<sal>$<hash>`), verificación con `MessageDigest.isEqual`, validación de clave (`LONGITUD_MINIMA_CLAVE`, combinación de letras y números). |
| `Rol.kt` | `enum`s | `Permiso` (conjunto de permisos por pantalla) y `Rol` (`ADMINISTRADOR`, `DOCENTE`, `REPRESENTANTE`) con su conjunto de permisos. |
| `Validaciones.kt` | `object` + sealed classes | Reglas de validación compartidas (email, cédula, nombres, códigos) y resultados (`Resultado<T>`, `ResultadoLogin`). No depende de Android (usables en JUnit local). |
| `RegistroArchivo.kt` | `object` | Persistencia del formulario de registro de estudiante en un **archivo de texto plano** (`registros.txt`) dentro del almacenamiento interno de la app (`filesDir`). Cada registro se guarda como una línea con los campos separados por `;` (`campo1;campo2;...`). Métodos: `guardarRegistro(context, campos)` (append + crea el archivo si no existe), `leerRegistros(context)` (devuelve las líneas no vacías) y `separarCampos(linea)` (divide la línea por el delimitador). Ante error devuelve `false` / lista vacía. |
| `ProyeccionAcademica.kt` | `object` | Motor de proyección: promedio final proyectado, promedio actual, clasificación de riesgo, materias en riesgo, recomendaciones, generación de alertas. |
| `AnalisisAcademico.kt` | `object` / data classes | Módulo 5 - Reglas del panel: `NivelRiesgo`, `EstadoMateria`, `EstadoEstudiante`, `AlertaPropuesta`, proponer alertas (riesgo / asistencia / tareas), recomendaciones para docente y representante, serie de tendencia, texto de correo. |
| `Graficos.kt` | `object` / classes | Módulo 5 - Gráficos de tendencia (MPAndroidChart): promedios por parcial y línea proyectada, límites con umbrales de riesgo. |
| `NotificadorAlertas.kt` | `object` | Módulo 5 - Notificaciones del sistema (canal `alertas_academicas`, permiso POST_NOTIFICATIONS, `avisarNuevas`) y avisos por correo (`ACTION_SENDTO`). |
| `PanelAcademico.kt` | `class` | Módulo 5 - Servicio del panel académico: evalúa la situación del estudiante (`EstadoEstudiante`) y sincroniza la tabla `alertas` (crear / actualizar / resolver). |
| `PanelInicio.kt` | extensiones / `fun` | Módulo 5 - Piezas UI de los paneles de inicio: encabezado por rol, KPIs, accesos rápidos, lista de "Requieren atención". |
| `PanelUi.kt` | extensiones / `fun` | Módulo 5 - Piezas UI del panel académico: indicadores estadísticos y filas de lista (misma apariencia que las listas de gestión). |
| `ReportePdf.kt` | `object` | Módulo 5 - Reporte PDF de seguimiento académico (PdfDocument, A4, recomendaciones docente/representante, firmas). |
| `SeguimientoEstudianteActivity.kt` | Activity | Módulo 5 - Seguimiento del estudiante (vista del representante y detalle del docente): resumen, riesgo, alertas, tendencia, recomendaciones, exportar PDF, correo, marcar leídas. |
| `ModelosAcademicos.kt` | `data classes` | Modelos del Módulo 1: `Curso`, `Materia`, `VinculoRepresentante`, `ResumenInstitucional`, `ResumenEstudiante`, `Parentescos`. |
| `ImportadorDatos.kt` | `enum` + class | `TipoImportacion` (USUARIOS, CURSOS, MATERIAS, ESTUDIANTES, VÍNCULOS) con columnas obligatorias/opcionales y plantilla CSV; `ImportadorDatos` ejecuta la importación insertando o actualizando (upsert), reportando errores por línea. |
| `LectorTabular.kt` | `object` | Lectura de archivos tabulares: CSV (coma, punto y coma o tabulador con detección automática, RFC 4180) y Excel `.xlsx` (ZIP/XML sin librerías externas). Límite de 10 MB. |
| `UiUtils.kt` | extensiones / `class` | Utilidades de interfaz: `toast`, `manejar` (resultado Exito/Error), `confirmar`, `dialogoFormulario`, listeners de `Spinner`, barra con color del rol, `DosLineasAdapter` (lista de dos líneas con título/subtítulo/etiqueta/colores). |
| `TrendLineView.kt` | `View` | Gráfico de línea personalizado (Canvas) para la tendencia de calificaciones, sin librerías externas. |
| `FechaPickerFragment.kt` | `DialogFragment` | Selección de fecha de nacimiento vía `DatePickerDialog`; implementa `FechaSeleccionadaListener`. |

### 4.3 Modelos de datos (data classes)

| Archivo | Tipo | Responsabilidad |
|---|---|---|
| `Registro.kt` | Data class | Modelo de datos del estudiante (`estudiantes`), incluye vínculo con curso (`cursoId`, null = sin matrícula). |
| `Usuario.kt` | Data class | Modelo de usuario con rol (`rolEnum`) y `nombreVisible`. La contraseña no viaja en el modelo: solo existe como hash en la BD. |
| `Calificacion.kt` | Data class | Modelo de calificación (estudiante, materia, parcial, tipo, nota, fecha). |
| `Tarea.kt` | Data class | Modelo de tarea (estudiante, materia, descripción, estado, fecha entrega, calificación). |
| `Asistencia.kt` | Data class | Modelo de asistencia (estudiante, fecha, presente, justificada). |
| `Alerta.kt` | Data class | Modelo de alerta (estudiante, materia, nivel, promedioProyectado, mensaje, fecha, leida). |

### 4.4 Registro en el `AndroidManifest.xml`

Actividades registradas:

```xml
<activity android:name=".RegistroActivity" android:exported="false" />
<activity android:name=".CalificacionActivity" android:exported="false" />
<activity android:name=".AsistenciaActivity" android:exported="false" />
<activity android:name=".TareaActivity" android:exported="false" />
<activity android:name=".DashboardDocenteActivity" android:exported="false" />
<activity android:name=".LoginActivity" android:exported="false" />
<activity android:name=".ConsultaActivity" android:exported="false" />
<activity android:name=".RegistroCuentaActivity" android:exported="false" />
<activity android:name=".AdminHomeActivity" android:exported="false" />
<activity android:name=".DocenteHomeActivity" android:exported="false" />
<activity android:name=".RepresentanteHomeActivity" android:exported="false" />
<activity android:name=".UsuariosActivity" android:exported="false" />
<activity android:name=".EstudiantesActivity" android:exported="false" />
<activity android:name=".CursosActivity" android:exported="false" />
<activity android:name=".MateriasActivity" android:exported="false" />
<activity android:name=".VinculosActivity" android:exported="false" />
<activity android:name=".ImportacionActivity" android:exported="false" />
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
| Registro e inicio de sesión con roles y permisos diferenciados | ✅ Implementado (cuentas en BD con hash PBKDF2, roles `administrador` / `docente` / `representante`, `Sesion` + `Permiso`, pantalla de inicio por rol). |
| Carga de estudiantes, cursos, materias y vínculos representante-estudiante | ✅ Implementado (CRUD + vínculos + importación masiva). |
| Importación masiva Excel/CSV | ✅ Implementada (`ImportacionActivity`, `LectorTabular`, `ImportadorDatos`, `TipoImportacion`), con datos de ejemplo en `datos-ejemplo/`. |
| Registro de calificaciones, asistencia e inasistencias | ✅ Implementado (insertar + consultar; actualizar/eliminar en calificaciones y tareas). |
| Tareas (entregada / pendiente / atrasada) | ✅ Implementado (insertar + eliminar; actualizar pendiente). |
| Proyección de rendimiento y recomendaciones | ✅ Implementado (motor `ProyeccionAcademica`). |
| Motor de alertas / clasificación de riesgo | ✅ Implementado (modelo `Alerta` + generación; panel `AnalisisAcademico` + sincronización `PanelAcademico`). |
| Dashboard docente (lista + gráfico tendencia) | ✅ Implementado. |
| Vista del representante | 🟨 Parcial (resumen académico con los estudiantes vinculados; panel completo con alertas y recomendaciones pendiente, Módulo 5). |
| Notificaciones (correo + in-app) | ⬜ Pendiente. |
| Reportes PDF | ⬜ Pendiente. |

**Conclusión:** El proyecto contiene la base funcional ampliada del módulo de captura de datos académicos (registro de estudiantes, calificaciones, asistencias y tareas), el motor de proyección y el dashboard del docente, además del **Módulo 1 de gestión institucional** (usuarios y roles, estudiantes, cursos, materias, vínculos, importación masiva) y del login con roles.

---

## 6. Otros artefactos relevantes

- **Documentos:** `planes-para-requerimientos/requerimientos_del_proyecto_notifyedume_pavialerta.md`, `planes-para-requerimientos/plan-requerimiento-sqlite.md`, `planes-para-requerimientos/estructura_del_proyecto_pavialerta.md`, `planes-para-requerimientos/plan_trabajo_requerimientos_pavialerta.md`.
- **Recursos:** `app/src/main/res/values/strings.xml` (textos en español), `colors.xml`, `themes.xml`, layouts en `res/layout/`, iconos y logos en `res/drawable/` y `res/mipmap-*/`.
- **Datos de ejemplo para importación:** carpeta `datos-ejemplo/` (CSVs de usuarios, cursos, materias, estudiantes y vínculos + `LEEME.md`).
- **Pruebas:** `ExampleUnitTest.kt` y `ExampleInstrumentedTest.kt` (solo ejemplos del template) y las pruebas propias del Módulo 1: `Modulo1Test.kt` (lógica pura: seguridad, validaciones, `LectorTabular`) y `Modulo1BaseDatosTest.kt` (SQLite real en memoria).
- **Usuarios de ejemplo disponibles para acceder al sistema** (definidos en `datos-ejemplo/` y creados en la BD por la importación masiva / siembra inicial):

| Cuenta | Correo | Contraseña | Rol |
|---|---|---|---|
| Administrador | `admin@pavialerta.com` | `Admin2026` | Administrador |
| Docente | `laura.ruiz@escuela.edu.ec` | `Docente2026` | Docente (Matemáticas 8A y 9A) |
| Docente | `jorge.vera@escuela.edu.ec` | `Docente2026` | Docente (Lengua 8A) |
| Representante | `rosa.mendez@correo.com` | `Familia2026` | Representante (Ana Lucía y Mateo) |
| Representante | `carlos.perez@correo.com` | `Familia2026` | Representante (Valentina) |

---

**Fin del documento de estructura.**
