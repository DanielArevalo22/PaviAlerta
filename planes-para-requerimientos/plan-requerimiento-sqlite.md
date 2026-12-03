# Plan de Implementación — Almacenamiento de Registros en SQLite

> **Proyecto:** PaviAlerta (`com.example.pavialerta`)
> **Requerimiento:** Desarrollar un formulario de registros utilizando SQLite; crear un Activity de consulta por cédula/ID con posibilidad de **actualizar** y **eliminar** registros, mostrando mensajes tras cada acción.
> **Estado:** Planificación (sin modificar el proyecto aún).

---

## 1. Contexto y estado actual del proyecto

- **Actividades existentes:** `MainActivity` (pantalla principal + sesión), `LoginActivity`, `RegistroActivity` (formulario), `ConsultaActivity` (a crear).
- **Persistencia actual:**
  - `SharedPreferences` → sesión activa del login.
  - Archivo de texto `registros.txt` (delimitado por `;`) → registros del formulario.
- **No existe aún** ningún uso de SQLite ni de `SQLiteOpenHelper`.
- **Campos del formulario de registro** (definidos en `RegistroActivity`):
  `cedula`, `nombres`, `apellidos`, `edad`, `nacionalidad`, `genero`, `estadoCivil`, `fechaNacimiento`, `nivelIngles` (RatingBar).

---

## 2. Objetivo del requerimiento

1. Almacenar los datos del formulario de registro en una **base de datos SQLite**.
2. Crear un **Activity de consulta** que permita buscar un registro por **cédula** (o ID definido).
3. Mostrar los datos recuperados **llenando el formulario** de la pantalla de consulta.
4. Permitir **actualizar** y **eliminar** el registro encontrado.
5. Mostrar **mensajes** (Toast / AlertDialog) tras cada acción (guardar, consultar, actualizar, eliminar).

---

## 3. Requisitos funcionales derivados

| Código | Requisito |
|---|---|
| RF1 | Al registrar un usuario, se inserta un registro en la tabla SQLite. |
| RF2 | La consulta se realiza por cédula (clave de búsqueda). |
| RF3 | Si existe el registro, se llenan los campos del formulario de consulta con sus datos. |
| RF4 | Si no existe, se informa al usuario (modal o Toast). |
| RF5 | Botón **"Actualizar"**: modifica el registro encontrado y muestra mensaje de éxito/error. |
| RF6 | Botón **"Eliminar"**: borra el registro (con confirmación) y muestra mensaje. |
| RF7 | Botón **"Cancelar/Volver"**: regresa a la pantalla anterior. |
| RF8 | Los mensajes deben ser claros tras cada acción. |

---

## 4. Diseño de la base de datos

### 4.1 Archivo y versión

- **Nombre del DB:** `pavialerta.db`
- **Versión:** `1` (incrementar si se cambia el esquema)

### 4.2 Tabla `registros`

| Columna | Tipo | Restricciones |
|---|---|---|
| `id` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `cedula` | TEXT | NOT NULL, UNIQUE |
| `nombres` | TEXT | NOT NULL |
| `apellidos` | TEXT | NOT NULL |
| `edad` | INTEGER | NOT NULL |
| `nacionalidad` | TEXT | NOT NULL |
| `genero` | TEXT | NOT NULL |
| `estado_civil` | TEXT | NOT NULL |
| `fecha_nacimiento` | TEXT | NOT NULL |
| `nivel_ingles` | REAL | NOT NULL |

### 4.3 SQL de creación

```sql
CREATE TABLE registros (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    cedula TEXT NOT NULL UNIQUE,
    nombres TEXT NOT NULL,
    apellidos TEXT NOT NULL,
    edad INTEGER NOT NULL,
    nacionalidad TEXT NOT NULL,
    genero TEXT NOT NULL,
    estado_civil TEXT NOT NULL,
    fecha_nacimiento TEXT NOT NULL,
    nivel_ingles REAL NOT NULL
);
```

---

## 5. Arquitectura propuesta

### 5.1 Capa de datos

- **`DBHelper.kt`** (nueva clase, extiende `SQLiteOpenHelper`):
  - `onCreate(db)`: crea la tabla `registros`.
  - `onUpgrade(db, oldVersion, newVersion)`: recrea la tabla (drop + create) en esta versión inicial.
  - Métodos CRUD:
    - `insertarRegistro(...) : Long`
    - `consultarPorCedula(cedula) : Registro?`
    - `actualizarRegistro(cedula, ...) : Int`
    - `eliminarRegistro(cedula) : Int`
    - `existeCedula(cedula) : Boolean`

- **`Registro.kt`** (data class, opcional pero recomendado): modelo para mapear una fila.

### 5.2 Capa de UI

- **`ConsultaActivity.kt`** (nueva actividad): pantalla de consulta/edición/eliminación.
- **`activity_consulta.xml`** (nuevo layout): mismo conjunto de campos que `activity_registro.xml` + campo de búsqueda por cédula + botones.

### 5.3 Adaptación de la capa existente

- **`RegistroActivity.kt`**: al pulsar "Registrar" (tras validar), además de guardar en el `.txt` (si se desea mantener la actividad anterior), **insertar el registro en SQLite**.
- **`MainActivity.kt`**: agregar una opción en el menú hamburguesa (o botón) para abrir `ConsultaActivity`.

---

## 6. Fases de implementación (paso a paso)

### Fase 1 — Crear la capa de base de datos

1. Crear `DBHelper.kt` en `com.example.pavialerta`.
2. Definir constantes: `DB_NAME = "pavialerta.db"`, `DB_VERSION = 1`, `TABLE_REGISTROS = "registros"`.
3. Implementar `onCreate` con el SQL de creación.
4. Implementar `onUpgrade` (drop table + onCreate).
5. Implementar métodos CRUD con `ContentValues` y `Cursor`.

### Fase 2 — Adaptar `RegistroActivity`

1. Instanciar `DBHelper` en `onCreate`.
2. En `registrarUsuario()`, tras validar todos los campos, llamar a `dbHelper.insertarRegistro(...)`.
3. Manejar el resultado:
   - `id > 0` → mensaje de éxito (Toast o AlertDialog).
   - `CONFLICT` / excepción → mensaje de error (ej. cédula duplicada).
4. (Opcional) Mantener el guardado en `.txt` si el docente lo exige; de lo contrario, reemplazarlo por SQLite.

### Fase 3 — Crear `ConsultaActivity` y su layout

1. Crear `activity_consulta.xml` reutilizando los campos del formulario:
   - Campo de búsqueda: `EditText` (`etBuscarCedula`) + botón **"Buscar"**.
   - Mismos campos editables: cédula (bloqueada o editable), nombres, apellidos, edad, nacionalidad (Spinner), género (Spinner), estado civil (RadioGroup), fecha (TextView + botón), nivel (RatingBar).
   - Botones: **"Actualizar"**, **"Eliminar"**, **"Cancelar"**.
2. Crear `ConsultaActivity.kt`:
   - `onCreate`: inflar layout, configurar spinners, listeners.
   - Botón "Buscar": tomar cédula, consultar en DB, si existe llenar campos; si no, mostrar mensaje.
   - Botón "Actualizar": validar, llamar a `actualizarRegistro`, mostrar mensaje.
   - Botón "Eliminar": confirmar con `AlertDialog`, luego `eliminarRegistro`, limpiar campos, mostrar mensaje.
   - Botón "Cancelar": `finish()`.

### Fase 4 — Navegación y Manifest

1. Registrar `ConsultaActivity` en `AndroidManifest.xml` (`exported="false"`).
2. Agregar entrada en el menú hamburguesa de `MainActivity` ("Consultar registros (SQLite)") o un botón en la pantalla principal.
3. (Opcional) Agregar acceso desde `RegistroActivity` ("Ver registros").

### Fase 5 — Validaciones y mensajes

- Validar campos antes de actualizar (igual que en registro).
- Confirmar eliminación con `AlertDialog` (evitar borrado accidental).
- Mensajes claros: "Registro guardado", "Registro encontrado", "No se encontró el registro", "Registro actualizado", "Registro eliminado", "Error al guardar/actualizar/eliminar".

### Fase 6 — Pruebas

1. Registrar varios usuarios desde `RegistroActivity`.
2. Abrir `ConsultaActivity`, buscar por cédula existente → verificar que los campos se llenan.
3. Buscar por cédula inexistente → verificar mensaje.
4. Actualizar un registro → verificar en DB y mensaje.
5. Eliminar un registro → verificar confirmación, eliminación y mensaje.
6. Verificar que los datos persisten al cerrar y reabrir la app.

---

## 7. Diseño de la UI (`ConsultaActivity`)

```
┌─────────────────────────────────────┐
│  Consultar / Editar Registro        │
├─────────────────────────────────────┤
│  [ Cédula a buscar ] [ Buscar ]     │
├─────────────────────────────────────┤
│  Cédula: ________ (bloqueada)       │
│  Nombres: ________                  │
│  Apellidos: ________                │
│  Edad: ________                     │
│  Nacionalidad: [Spinner]            │
│  Género: [Spinner]                  │
│  Estado civil: (RadioGroup)         │
│  Fecha: [Seleccionar fecha]         │
│  Nivel de inglés: [RatingBar]       │
├─────────────────────────────────────┤
│  [ Actualizar ] [ Eliminar ]        │
│  [ Cancelar ]                       │
└─────────────────────────────────────┘
```

- Reutilizar estilos y colores del proyecto (`#6750A4` para títulos, `Theme.PaviAlerta`).
- La cédula encontrada puede quedar bloqueada (`isEnabled = false`) para no cambiar la clave de búsqueda.

---

## 8. Validaciones y mensajes

| Acción | Validación | Mensaje de éxito | Mensaje de error |
|---|---|---|---|
| Buscar | Cédula no vacía | "Registro encontrado" | "No se encontró el registro" |
| Actualizar | Todos los campos válidos | "Registro actualizado correctamente" | "Error al actualizar" / "Complete todos los campos" |
| Eliminar | Confirmación del usuario | "Registro eliminado" | "Error al eliminar" / "No hay registro cargado" |

---

## 9. Checklist de entrega (del requerimiento)

- [ ] El proyecto parte del formulario de la actividad anterior.
- [ ] Se utiliza SQLite para almacenar los registros.
- [ ] Existe un Activity con diseño para consulta por cédula/ID.
- [ ] La información recuperada aparece llena con los datos respectivos.
- [ ] Se puede **actualizar** un registro.
- [ ] Se puede **eliminar** un registro.
- [ ] Se muestran mensajes respectivos luego de cada acción.
- [ ] Los cambios se integran con la navegación del proyecto (menú principal).

---

## 10. Consideraciones y riesgos

- **Concurrencia:** las operaciones de DB se ejecutarán en el hilo principal (aceptable para este proyecto didáctico). Si se desea, usar `AsyncTask` o coroutines en una iteración futura.
- **Versión de DB:** si se cambia el esquema, incrementar `DB_VERSION` y manejar `onUpgrade`.
- **Duplicados:** la cédula es `UNIQUE`; al insertar una cédula existente se capturará la excepción y se mostrará un mensaje.
- **Compatibilidad:** se mantiene el formulario existente; no se rompe la navegación actual (login/sesión).
- **Coexistencia con `.txt`:** se puede mantener el archivo de texto de la actividad anterior o reemplazarlo; se recomienda mantener ambos solo si el docente lo exige.

---

## 11. Archivos a crear / modificar (resumen)

| Archivo | Acción |
|---|---|
| `DBHelper.kt` | Crear |
| `Registro.kt` (data class) | Crear (opcional) |
| `ConsultaActivity.kt` | Crear |
| `activity_consulta.xml` | Crear |
| `RegistroActivity.kt` | Modificar (insertar en SQLite) |
| `MainActivity.kt` | Modificar (agregar opción en menú) |
| `AndroidManifest.xml` | Modificar (registrar `ConsultaActivity`) |
| `strings.xml` | Modificar (nuevos textos) |

---

**Fin del plan.** Este documento servirá de guía para la implementación cuando se autorice la modificación del proyecto.
