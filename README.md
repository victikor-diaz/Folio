# Folio

Agenda personal para Android: tareas, proyectos, rutinas, horario de clases y calendario en una sola app, con avisos que de verdad suenan y sincronización entre celulares.

Hecha en **Kotlin** con **Jetpack Compose** y **Material 3**.

## Qué hace

- **Hoy**: lo que toca en el día (tareas, rutinas, clases y eventos) en una sola lista.
- **Calendario**: vista mensual con cumpleaños, eventos y parciales, marcados con el color de cada proyecto.
- **Proyectos**: proyectos y subproyectos con color, foto y descripción; los de tipo universidad agrupan materias.
- **Horario de clases**: por día o como cuadrícula semanal; detecta clases que se cruzan y las pone lado a lado.
- **Rutinas**: hábitos por días de la semana con un mapa de calor del progreso.
- **Avisos configurables**: notificación o alarma de pantalla completa, varias anticipaciones (por ejemplo, a la hora y 1 h antes), sonido, vibración, mensaje propio y repetición hasta marcar como hecho.
- **Widgets**: "Hoy" y "Calendario" en la pantalla de inicio.
- **Sincronización**: inicio de sesión con Google y copia en la nube con Firestore.
- **Tres diseños** a elegir en Ajustes: *Papel y hoja*, *Ámbar* y *Noche*.

## Tecnología

| Área | Herramientas |
| --- | --- |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Arquitectura | ViewModel + `StateFlow`, corrutinas |
| Datos locales | Room (KSP), DataStore Preferences |
| Nube | Firebase Auth (Google con Credential Manager), Cloud Firestore |
| Avisos | AlarmManager, `BroadcastReceiver`, servicio en primer plano para alarmas |
| Widgets | App Widgets con `RemoteViews` y `RemoteViewsService` |
| Build | Gradle Kotlin DSL, catálogo de versiones (`libs.versions.toml`) |

Android 7.0 (API 24) o superior. Compila con SDK 36.

## Estructura

```
app/src/main/java/com/example/folio/
├── data/      Entidades, DAOs y base de datos Room; ajustes en DataStore
├── ui/        App, ViewModel, editores y pantallas (screens/) con sus componentes
├── notify/    Programación de recordatorios, notificaciones y alarmas
├── sync/      Inicio de sesión con Google y sincronización con Firestore
├── widget/    Widgets de "Hoy" y "Calendario"
└── util/      Fechas y fotos
```

Las reglas de Firestore (`firestore.rules`) dejan que cada cuenta lea y escriba solo su propia carpeta.

## Cómo compilarlo

1. Clona el repositorio y ábrelo en Android Studio.
2. Crea un proyecto en [Firebase](https://console.firebase.google.com/), agrega una app Android con el paquete `com.example.folio` y activa **Authentication → Google** y **Cloud Firestore**.
3. Descarga tu `google-services.json` y ponlo en `app/` (no está en el repositorio).
4. Ejecuta la app desde Android Studio o con:

   ```
   ./gradlew installDebug
   ```

## Autor

**Victor Manuel Díaz Ramírez** · [@victikor-diaz](https://github.com/victikor-diaz)
