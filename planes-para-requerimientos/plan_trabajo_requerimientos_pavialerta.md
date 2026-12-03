# Plan de Trabajo — Requerimientos faltantes de PaviAlerta (NotifyEduMe)

> **Proyecto:** PaviAlerta (`com.example.pavialerta`)
> **Fuente de requerimientos:** `planes-para-requerimientos/requerimientos_del_proyecto_notifyedume_pavialerta.md`
> **Documento de estructura base:** `planes-para-requerimientos/estructura_del_proyecto_pavialerta.md`
> **Estado:** En implementación (Módulos 1, 2, 3, motor de alertas y panel/notificaciones completados en el código; notificaciones push y reportes PDF en progreso/integrado)

---

## 1. Objetivo del plan

Detallar **qué requerimientos faltan por implementar** para que PaviAlerta cumpla con el alcance definido en los requerimientos de NotifyEduMe, y proponer un plan de trabajo por fases para abordarlos.

---

## 2. Requerimientos ya cubiertos / en proceso

| Módulo / Requerimiento | Estado |
|---|---|
| Persistencia de datos del formulario (SQLite + archivo `.txt`) | ✅ Implementado (`DBHelper`, `Registro`, `RegistroArchivo`) |
| Búsqueda, actualización y eliminación de registros por cédula | ✅ Implementado (`ConsultaActivity`) |
| Inicio de sesión (credenciales actuales) | ✅ Implementado (usuarios en BD con roles: `LoginActivity`, `Sesion`, `Rol`) |

---

## 3. Requerimientos pendientes detectados (según el documento de requerimientos)

### 3.1 Módulo 1 — Gestión de usuarios, roles y datos académicos (Responsable: José Arevalo)

| # | Requerimiento / Actividad | Estado |
|---|---|---|
| M1-1 | Registro e inicio de sesión con **roles y permisos diferenciados** (administrativo, docente, representante) | ✅ Implementado (`Sesion`, `Rol`/`Permiso`, `Seguridad`, actividades por rol) |
| M1-2 | Carga y actualización de **estudiantes, cursos, materias** y **vínculos representante-estudiante** | ✅ Implementado (CRUD + `AcademicoRepository` + importación) |
| M1-3 | **Importación masiva** de datos desde archivos Excel/CSV | ✅ Implementada (`ImportacionActivity`, `LectorTabular`, `ImportadorDatos`) |
| M1-4 | Base de datos central y API que alimente al resto de módulos | 🟨 Parcial (`AcademicoRepository` centraliza la BD local SQLite; migración a remota futura) |

### 3.2 Módulo 2 — Registro de calificaciones, asistencia y tareas (Responsable: Adam García)

| # | Requerimiento / Actividad | Estado |
|---|---|---|
| M2-1 | Ingreso de calificaciones por **parcial, materia y tipo de evaluación** | ✅ Implementado (`CalificacionActivity`, `RegistroAcademico`) |
| M2-2 | Control de asistencia e **inasistencias (justificadas / no justificadas)** | ✅ Implementado (`AsistenciaActivity`, `AcademicoRepository.registrarAsistencia`) |
| M2-3 | Asignación y seguimiento de tareas: **entregada / pendiente / atrasada** | ✅ Implementado (`TareaActivity`; las pendientes vencidas pasan a atrasadas automáticamente) |
| M2-4 | Consulta de historial por estudiante filtrado por **periodo** | ✅ Implementado (`HistorialEstudianteActivity`, `AcademicoRepository.historial`) |

### 3.3 Módulo 3 — Proyección del rendimiento y recomendaciones personalizadas (Responsable: Miguel Mora)

> *Nota: en el documento el responsable figura asignado al "Módulo 4"; se mantiene la coherencia con el desglose original.*

| # | Requerimiento / Actividad | Estado |
|---|---|---|
| M3-1 | Cálculo de **proyección del promedio final por materia** según tendencia de notas | ✅ Implementado (`ProyeccionAcademica.proyectarMateria` / `proyectarPromedioFinal`; regresión corregida para un solo parcial) |
| M3-2 | Identificación de **materias y temas específicos** que requieren refuerzo | ✅ Implementado (`materiasEnRiesgo` + `NivelRiesgo` alto/medio) |
| M3-3 | Generación de **recomendaciones personalizadas** (docente: estrategias de refuerzo; representante: acompañamiento en casa) | ✅ Implementado (`generarRecomendaciones`, `recomendacionesDocente`, `recomendacionesRepresentante`) |
| M3-4 | Visualización comparativa **rendimiento actual vs. proyectado** | ✅ Implementado (`EstadoMateria`, `Graficos`, paneles, dashboard, PDF) |

### 3.4 Módulo 5 — Panel de visualización y notificaciones (Responsable: José Arevalo)

| # | Requerimiento / Actividad | Estado |
|---|---|---|
| M5-1 | **Dashboard del docente**: estudiantes en riesgo por curso + **gráficos de tendencia** | ✅ Implementado (`DashboardDocenteActivity`, `DocenteHomeActivity`, `Graficos` con MPAndroidChart) |
| M5-2 | **Vista del representante**: resumen de situación académica de su representado, alertas activas y recomendaciones | ✅ Implementado (`RepresentanteHomeActivity`, `SeguimientoEstudianteActivity`) |
| M5-3 | Sistema de **notificaciones** (correo electrónico + alertas dentro de la app) | ✅ Implementado (`NotificadorAlertas`: notificaciones del sistema, alertas en la app y correo mediante la app de correo del dispositivo) |
| M5-4 | **Reportes exportables en PDF** para reuniones con representantes | ✅ Implementado (`ReportePdf` con `PdfDocument`) |

### 3.5 Módulo faltante (según nota del documento)

| # | Requerimiento / Actividad | Estado |
|---|---|
| M4-1 | **Motor de alertas / clasificación de riesgo** (umbrales e indicadores de clasificación automática) | ❌ No implementado |

---

## 4. Plan de trabajo propuesto (por fases)

### Fase 0 — Consolidación de la base actual (pre-requisitos internos)

1. Revisar/refactorizar el esquema SQLite actual (`registros`) hacia el modelo académico (estudiantes, cursos, materias, calificaciones, asistencias, tareas, alertas, proyecciones, recomendaciones).
2. Sustituir las credenciales hardcodeadas de `LoginActivity` por autenticación con usuarios persistidos en BD + control de **roles** (administrativo / docente / representante).
3. Definir el patrón de arquitectura de capas (UI / datos / dominio / motor de riesgo) sobre el proyecto actual.

### Fase 1 — Módulo 2: Captura de datos académicos (Responsable: Adam García)

1. Diseñar tablas: `cursos`, `materias`, `estudiantes`, `calificaciones`, `asistencias`, `tareas`.
2. Implementar UI de registro de calificaciones por parcial/materia/tipo de evaluación.
3. Implementar control de asistencia e inasistencias (justificadas / no justificadas).
4. Implementar tareas con estados *entregada / pendiente / atrasada*.
5. Consulta de historial por estudiante filtrado por periodo.

### Fase 2 — Motor de proyección y recomendaciones (Responsable: Miguel Mora)

1. Implementar cálculo de proyección del promedio final por materia.
2. Identificar materias/temas prioritarios de refuerzo.
3. Generar recomendaciones personalizadas para docente y representante.
4. Visualizar comparativa actual vs. proyectado.

> **Estado: COMPLETA e INTEGRADA al flujo del Módulo 3.** La proyección alimenta las alertas
> (`AnalisisAcademico.proponerAlertas` → `PanelAcademico.sincronizarAlertas` → notificaciones
> `NotificadorAlertas` → paneles `PanelInicio`/`PanelUi`/`DashboardDocente`/`SeguimientoEstudiante`)
> y las recomendaciones (`recomendacionesDocente` / `recomendacionesRepresentante`) se presentan
> en la UI y en el `ReportePdf`.

### Fase 3 — Motor de alertas / clasificación de riesgo (Módulo faltante) y notificaciones

1. Definir indicadores y umbrales de clasificación (bajo / medio / alto riesgo).
2. Integrar generación de alertas al flujo de proyección.
3. Configurar notificaciones por correo electrónico y dentro de la app.

### Fase 4 — Panel de visualización y reportes (Responsable: José Arevalo)

1. Dashboard del docente con estudiantes en riesgo por curso y gráficos de tendencia.
2. Vista del representante (resumen, alertas activas, recomendaciones).
3. Generación de reportes en PDF para reuniones con representantes.

### Fase 5 — Integración, pruebas y pulido

1. Conectar los módulos entre sí (flujo: captura → proyección → alertas → notificación → panel).
2. Pruebas unitarias y de integración.
3. Ajustes finales y documentacion de uso.

---

## 5. Dependencias entre fases (resumen)

| Fase | Requiere previamente | Bloquea |
|---|---|---|
| 0 | — | 1, 2, 4 |
| 1 | 0 (esquema BD base) | 2, 4 |
| 2 | 1 (datos de entrada) | 3, 4 |
| 3 | 2 (alertas derivadas de proyección) | 4 |
| 4 | 3 (alertas listas para notificar/panel) | — |
| 5 | Todas | — |

---

## 6. Consideraciones y riesgos

- **Arquitectura actual:** el proyecto usa Activities monolíticas + `SQLiteOpenHelper` sin arquitectura de capas; se recomienda migrar gradualmente a una estructura por capas antes de crecer el motor de riesgo.
- **Autenticación:** sin roles reales el sistema no puede diferenciar docente vs. representante en los paneles.
- **Notificaciones por correo:** requerirá integración externa (p. ej. API de correo) aún no contemplada en dependencias.
- **Gráficos:** los dashboards requieren librerías de gráficos (ej. MPAndroidChart / AchartEngine) por añadir.
- **PDF:** requerirá librería (ej. iText / PdfDocument).

---

## 7. Archivos / áreas que se verán afectados en la implementación

| Área | Acción futura |
|---|---|
| `app/build.gradle.kts` | Agregar dependencias (Room/Corrutinas, gráficos, PDF, notificaciones). |
| `DBHelper.kt` | Evolucionar esquema y agregar acceso a nuevas tablas. |
| `LoginActivity.kt` | Implementar login por roles. |
| Nuevos Activities / Fragments / ViewModels | Registrar calificaciones, dashboard, paneles, etc. |
| `AndroidManifest.xml` | Registrar nuevas actividades. |
| `res/layout/`, `res/values/` | Nuevos layouts y strings. |

---

**Fin del plan de trabajo.**
