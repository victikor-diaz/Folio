# Folio: documentación técnica

Detalle de cómo funciona la app por dentro. La presentación del proyecto está en el [README](../README.md).

- [Arquitectura](#arquitectura)
- [Datos en el teléfono](#datos-en-el-teléfono)
- [Avisos y alarmas](#avisos-y-alarmas)
- [Horario de clases](#horario-de-clases)
- [Widgets](#widgets)
- [Sincronización](#sincronización)
- [Firebase](#firebase)
- [Diseños](#diseños)
- [Permisos](#permisos)
- [Pruebas](#pruebas)
- [Limitaciones y pendientes](#limitaciones-y-pendientes)

## Arquitectura

Un solo módulo, `app`, con el paquete `com.example.folio`:

| Carpeta | Qué tiene |
| --- | --- |
| `data/` | entidades, consultas y migraciones de Room; ajustes en DataStore; datos iniciales |
| `ui/` | navegación, un ViewModel para toda la app, editores, pantallas (`screens/`), componentes y tema |
| `notify/` | cálculo y programación de avisos, notificaciones y alarma de pantalla completa |
| `sync/` | inicio de sesión con Google y copia entre Room y Firestore |
| `widget/` | los widgets «Hoy» y «Calendario» |
| `util/` | fechas en español y fotos de proyecto |

Room es la única fuente de la interfaz. `FolioViewModel` junta las tablas en un solo `StateFlow<FolioData>`, y las pantallas calculan a partir de ahí la agenda, las rachas, los huecos y las cargas. La nube y los widgets también pasan por Room: cualquier cambio, venga de donde venga, llega a la pantalla por el mismo camino.

`FolioApplication` crea a mano la base de datos, los ajustes, el programador de avisos y la sincronización, sin librería de inyección.

La navegación tiene cinco secciones en la barra inferior (Hoy, Calendario, Proyectos, Rutinas y Ajustes) y una pantalla de detalle por proyecto.

## Datos en el teléfono

`folio.db` es una base de Room en la versión 4, con siete tablas:

| Tabla | Contenido |
| --- | --- |
| `projects` | nombre, proyecto que lo contiene, color, tipo (proyecto o universidad), descripción, orden y foto |
| `tasks` | título, proyecto, fecha y hora opcionales, notas, si está hecha y su aviso |
| `routines` | nombre, color, días de la semana, hora opcional y su aviso |
| `routine_logs` | los días en que se cumplió cada rutina |
| `events` | eventos, parciales y cumpleaños, con repetición anual opcional y su aviso |
| `subjects` | materias: color, universidad e intensidad horaria semanal |
| `class_sessions` | bloques del horario: materia, día, hora de inicio, hora de fin y salón |

- Hay tres migraciones (1 a 2, 2 a 3 y 3 a 4), así que actualizar la app conserva los datos.
- Los identificadores son aleatorios y menores a un millón. Así dos teléfonos sin conexión difícilmente crean el mismo, y el número cabe en el código con el que Android distingue cada aviso.
- La foto de un proyecto se recorta en cuadrado, se reduce a 320 × 320 y se guarda como JPEG en Base64 dentro de la misma fila.
- Al borrar un proyecto, sus tareas quedan sin proyecto; no se borran.
- El diseño elegido y el estado de la sincronización van en DataStore.
- La primera vez que se abre la app, `data/Seed.kt` inserta una lista inicial de proyectos y tareas, que se puede editar o borrar.

## Avisos y alarmas

Las tareas, las rutinas y los eventos se pueden avisar de dos formas:

- **Notificación**, con cuatro sonidos: suave, normal, urgente y silencio. Cada uno es un canal de Android.
- **Alarma** de pantalla completa, con el tono del sistema o un audio propio. Un servicio en primer plano la hace sonar con volumen creciente y la detiene sola a los 3 minutos.

Cada elemento admite hasta seis anticipaciones, un mensaje propio, vibración e «insistir», que repite el aviso cada 10 minutos hasta marcarlo como hecho. Los eventos no se marcan como hechos, así que no insisten. Desde el aviso se puede marcar como hecho o posponer 10 minutos o 1 hora.

Cómo se programan, en `notify/ReminderScheduler.kt`:

1. `taskTriggers`, `routineTriggers` y `eventTriggers` calculan la próxima hora de cada anticipación. Son funciones sin dependencias de Android y son las que cubren las pruebas unitarias.
2. Lo que no tiene hora, como un cumpleaños o una tarea de todo el día, avisa a las 9:00.
3. Las alarmas usan `setAlarmClock` y las notificaciones `setExactAndAllowWhileIdle`. Si el sistema no permite alarmas exactas, se usa la versión aproximada.
4. `ReminderReceiver` vuelve a programar todo al reiniciar el teléfono, actualizar la app o cambiar la hora o la zona horaria.

Las clases del horario no tienen avisos.

## Horario de clases

Las materias pertenecen a un proyecto, por lo general de tipo universidad, y sus clases se repiten cada semana.

- **Día**: cuántas clases hay, cuántas horas suman, los huecos de 30 minutos o más y qué tareas, eventos o rutinas caen ese día. Las clases que se cruzan se muestran una al lado de la otra.
- **Semana**: una cuadrícula con una columna por día. Los cruces se reparten en carriles.
- **Intensidad**: compara las horas programadas de cada materia con su intensidad horaria oficial, si se escribió.

## Widgets

Los dos usan `RemoteViews`, porque la lista, las casillas y la navegación del mes necesitan `RemoteViewsService`.

- **Hoy**: progreso del día, pendientes con casilla y un botón para crear.
- **Calendario**: mes navegable con los colores de los proyectos. Al tocar un día muestra su agenda; sin día elegido, los próximos 30 días.

Se repintan cuando cambia la base de datos, pasada la medianoche y cada 15 minutos mientras queden cosas con hora para hoy. No muestran las clases y siempre usan los colores de «Papel y hoja».

## Sincronización

Es opcional. Sin cuenta, todo queda en el teléfono. Con una cuenta de Google, `sync/CloudSync.kt` copia los cambios entre Room y Firestore en los dos sentidos.

Cada elemento es un documento en `users/{uid}/items/{tipo_id}`, por ejemplo `task_48213`. Hay siete tipos: `project`, `task`, `routine`, `event`, `logs`, `subject` y `class`.

- **Primera vez en un teléfono**: si la cuenta ya tiene datos, reemplazan a los locales; si está vacía, se sube lo que hay en el teléfono.
- **Sin conexión**: los cambios quedan en la caché de Firestore y se envían al volver la red.
- **Solo lo que cambió**: se compara contra el último estado en el que Room y la nube coincidían.
- **Rutinas**: los días cumplidos se unen en vez de reemplazarse, para que dos teléfonos sin conexión no se borren marcas.
- **Versiones distintas**: las escrituras usan `merge`, así que un teléfono sin actualizar no borra campos que no conoce.
- Si el mismo elemento se edita en dos teléfonos, queda la última escritura que llegue a Firestore.

[`firestore.rules`](../firestore.rules) solo deja que cada cuenta lea y escriba su propia carpeta.

## Firebase

La app compila y funciona sin Firebase. `app/build.gradle.kts` activa el plugin de Google solo si existe `app/google-services.json`; sin ese archivo, Ajustes indica que los datos se quedan en el teléfono y no muestra el inicio de sesión.

Para activar la copia en la nube:

1. Crea un proyecto en la [consola de Firebase](https://console.firebase.google.com/) y agrega una app Android con el paquete `com.example.folio`.
2. Agrega la huella SHA-1 de tu firma de depuración. `./gradlew signingReport` la muestra.
3. En Authentication, activa el proveedor Google.
4. Crea la base de datos de Cloud Firestore.
5. Descarga `google-services.json` y guárdalo en `app/`. [`app/google-services.example.json`](../app/google-services.example.json) muestra la forma que debe tener: necesita un cliente de tipo 1 (Android) y uno de tipo 3 (web), que es el que usa el inicio de sesión.
6. Publica las reglas con `npx firebase-tools deploy --only firestore:rules --project ID_DEL_PROYECTO`, o pégalas en la consola.
7. Vuelve a compilar.

`google-services.json` está en `.gitignore`. No lo subas al repositorio.

## Diseños

Se elige en Ajustes y cambia colores, tipografía y mapas de actividad:

| Diseño | Tipografía | Carácter |
| --- | --- | --- |
| Papel y hoja | Plus Jakarta Sans | claro, con los verdes del logo |
| Ámbar | Nunito | claro y cálido |
| Noche | Manrope | oscuro, con acento turquesa |

Las tres fuentes van dentro de la app. El tema no sigue el modo oscuro del sistema: manda el diseño elegido.

## Permisos

| Permiso | Para qué |
| --- | --- |
| `POST_NOTIFICATIONS` | mostrar los avisos; se pide desde Android 13 |
| `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` | avisar a la hora exacta |
| `USE_FULL_SCREEN_INTENT` | abrir la alarma sobre la pantalla bloqueada |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | hacer sonar la alarma |
| `RECEIVE_BOOT_COMPLETED` | volver a programar los avisos al reiniciar |
| `VIBRATE`, `WAKE_LOCK` | vibrar y encender la pantalla con la alarma |

El acceso a internet lo agregan las librerías de Firebase. Las fotos y los tonos se eligen con las pantallas del sistema, sin permiso de almacenamiento.

## Pruebas

| Prueba | Qué revisa |
| --- | --- |
| `RemindersTest`, 8 unitarias | hora de aviso sin hora fija, tareas vencidas o hechas, días de las rutinas, cumpleaños anuales y del 29 de febrero, varias anticipaciones y sus textos |
| `ExampleInstrumentedTest`, 1 instrumentada | que la app instalada tenga el paquete esperado |

GitHub Actions compila la app sin `google-services.json` y corre las pruebas unitarias en cada push a `main` y en cada pull request. La instrumentada necesita un dispositivo y no corre ahí.

## Limitaciones y pendientes

- La interfaz, las migraciones de Room y la sincronización no tienen pruebas automáticas.
- El paquete `com.example.folio` no se acepta en Google Play; hay que cambiarlo antes de publicar.
- La versión de lanzamiento no tiene firma propia ni reducción de código configuradas.
- La materia tiene un campo para el profesor en la base de datos, pero ninguna pantalla lo usa todavía.
- La app está solo en español.
