# NotifyEduMe (PaviAlerta)
**Sistema de alertas tempranas y proyección del rendimiento académico**

* **Grupo:** Grupo 3
* **Sector Macro:** Educación

---

## 1. Descripción del Problema y Propuesta

### Problemática
En muchas instituciones educativas, el bajo rendimiento de un estudiante se detecta cuando ya es tarde (al cierre del parcial o del quimestre), momento en el cual las calificaciones están definidas y las oportunidades de recuperación son limitadas. Aunque la información necesaria para anticiparse existe (notas, inasistencias y tareas pendientes), esta se encuentra dispersa y rara vez se analiza de forma conjunta. Además, los representantes suelen enterarse de la situación académica de sus hijos de manera tardía.

### Propuesta de Solución
Se propone un sistema complementario a los procesos académicos existentes que analiza de forma automática las calificaciones, las inasistencias y las tareas pendientes de cada estudiante para identificar señales tempranas de necesidad de refuerzo académico. A partir de este análisis, el sistema proyecta el rendimiento esperado y envía recomendaciones personalizadas tanto al representante como al docente, permitiendo que ambos actúen a tiempo.

---

## 2. Objetivos

### Objetivo General
Proponer un sistema de alertas tempranas y proyección del rendimiento académico que permita detectar oportunamente a los estudiantes con riesgo de bajo desempeño y brindar recomendaciones personalizadas a docentes y representantes para mejorar los resultados educativos.

### Objetivos Específicos
* Integrar en un solo sistema la información de calificaciones, asistencia y tareas de cada estudiante.
* Definir indicadores y umbrales que permitan clasificar el nivel de riesgo académico de forma automática.
* Proyectar el rendimiento esperado del estudiante a partir de su tendencia actual.
* Generar recomendaciones personalizadas de refuerzo dirigidas al docente y al representante.
* Facilitar la comunicación oportuna entre la institución y las familias mediante alertas y paneles de seguimiento.

---

## 3. Estructura y Requerimientos por Módulos

> **Nota sobre la estructura del documento fuente:** El documento indica que la propuesta está compuesta por 5 módulos; sin embargo, en la tabla resumen y en el desglose detallado solo se especifican 4 módulos (saltando del Módulo 3 al Módulo 5, y faltando el módulo de motor de alertas/clasificación de riesgo). A continuación se detallan los módulos tal como figuran en el documento original.

### Resumen de Asignación

| N.º | Módulo | Responsable | Rol en Documento |
| :--- | :--- | :--- | :--- |
| 1 | Gestión de usuarios, roles y datos académicos | José Arevalo | Módulo 1 |
| 2 | Registro de calificaciones, asistencia y tareas | Adam García | Módulo 2 |
| 3 | Proyección del rendimiento y recomendaciones personalizadas | Miguel Mora | Módulo 4 |
| 4 | Panel de visualización y notificaciones | José Arevalo | Módulo 5 |

---

### Módulo 1: Gestión de usuarios, roles y datos académicos
* **Responsable:** José Arevalo
* **Descripción:** Administra el acceso al sistema (administrativos, docentes y representantes) y centraliza la información académica base de cada estudiante.
* **Requerimientos / Actividades:**
  * Registro e inicio de sesión con roles y permisos diferenciados.
  * Carga y actualización de estudiantes, cursos, materias y vínculos representante-estudiante.
  * Importación masiva de datos desde archivos Excel/CSV de las instituciones.
  * Implementación de base de datos central y API que alimente al resto de módulos.

### Módulo 2: Registro de calificaciones, asistencia y tareas
* **Responsable:** Adam García
* **Descripción:** Permite al docente registrar el desempeño diario de sus estudiantes, constituyendo la materia prima del análisis.
* **Requerimientos / Actividades:**
  * Ingreso de calificaciones por parcial, materia y tipo de evaluación.
  * Control de asistencia e inasistencias (diferenciando entre justificadas y no justificadas).
  * Asignación y seguimiento de tareas con estados definidos: *entregada*, *pendiente* o *atrasada*.
  * Consulta de historial por estudiante filtrado por periodo.

### Módulo 3: Proyección del rendimiento y recomendaciones personalizadas
* **Responsable:** Miguel Mora
* **Descripción:** Estima cómo terminaría el estudiante el periodo si mantiene su tendencia actual y genera sugerencias de refuerzo.
* **Requerimientos / Actividades:**
  * Cálculo de proyección del promedio final por materia según la tendencia de notas.
  * Identificación de materias y temas específicos que requieren refuerzo académico.
  * Generación de recomendaciones personalizadas para el docente (estrategias de refuerzo) y para el representante (acompañamiento en casa).
  * Visualización comparativa entre el rendimiento actual y el proyectado.

### Módulo 5: Panel de visualización y notificaciones
* **Responsable:** José Arevalo
* **Descripción:** Presenta los resultados a cada tipo de usuario y entrega las alertas y recomendaciones por los canales adecuados.
* **Requerimientos / Actividades:**
  * **Dashboard del docente:** Visualización de estudiantes en riesgo por curso, acompañado de gráficos de tendencia.
  * **Vista del representante:** Resumen de la situación académica de su representado, alertas activas y recomendaciones.
  * Sistema de notificaciones mediante correo electrónico y alertas dentro de la aplicación.
  * Generación de reportes exportables en formato PDF para reuniones con representantes.

---

## 4. Beneficios Esperados

* **Detección temprana:** Identificación de problemas académicos antes del cierre del periodo evaluativo.
* **Mejor uso del tiempo docente:** Permite a los docentes priorizar la atención en los estudiantes que más necesitan apoyo.
* **Familias informadas:** Los representantes reciben información clara y oportuna sobre el desempeño de sus hijos.
* **Menor riesgo de repitencia:** El refuerzo académico a tiempo contribuye a reducir las tasas de repitencia y deserción escolar.