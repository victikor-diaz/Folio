<p align="center">
  <img src="docs/readme/banner.svg" width="100%" alt="Folio: proyectos, tareas, clases y rutinas en una sola agenda. App para Android con Kotlin y Jetpack Compose. A la derecha, el mapa de constancia de las últimas 26 semanas y tres rutinas que se marcan como hechas.">
</p>

<p align="center">
  <a href="https://kotlinlang.org"><img src="docs/readme/insignias/kotlin.svg" height="20" alt="Kotlin 2.0"></a>
  <a href="https://developer.android.com/compose"><img src="docs/readme/insignias/compose.svg" height="20" alt="Jetpack Compose con Material 3"></a>
  <a href="#instalación-y-uso"><img src="docs/readme/insignias/android.svg" height="20" alt="Android 7.0 o superior"></a>
  <a href="docs/TECNICO.md#firebase"><img src="docs/readme/insignias/firebase.svg" height="20" alt="Firebase, opcional"></a>
  <a href="https://github.com/victikor-diaz/Folio/actions/workflows/revision.yml"><img src="docs/readme/insignias/revision.svg" height="20" alt="Revisión en GitHub Actions"></a>
  <a href="LICENSE"><img src="docs/readme/insignias/licencia.svg" height="20" alt="Licencia: todos los derechos reservados"></a>
</p>

Agenda personal para Android que reúne proyectos, tareas, horario de clases, eventos y rutinas. Está pensada para quien reparte la semana entre la universidad, sus proyectos y sus hábitos, y necesita avisos que suenen a tiempo.

Está hecha en Kotlin con Jetpack Compose y Material 3. Los datos se guardan en el teléfono con Room y todo funciona sin conexión; la copia en la nube con Firebase es opcional.

## Demo

<img src="docs/readme/demo.gif" width="100%" alt="Recorrido por Folio: Hoy con clases, tareas y una rutina que se marca; el calendario del mes; el horario semanal; la carga de cada proyecto; las rutinas con su racha; el editor de un aviso y la alarma que suena a las 19:00; el widget en la pantalla de inicio, y los diseños Ámbar y Noche.">

<table>
  <tr>
    <td width="25%"><img src="docs/readme/hoy.png" alt="Hoy: la tira de la semana, el mapa de actividad con 52 días seguidos y las tres clases del día con su hora y salón."></td>
    <td width="25%"><img src="docs/readme/calendario.png" alt="Calendario de noviembre: los días con actividades llevan los iconos de sus proyectos y, debajo, la agenda del día elegido."></td>
    <td width="25%"><img src="docs/readme/horario.png" alt="Horario de la semana: 19 horas de clase, el aviso del próximo parcial y la cuadrícula de materias de lunes a viernes."></td>
    <td width="25%"><img src="docs/readme/alarma.png" alt="Alarma de pantalla completa a las 19:00 para grabar la entrevista del episodio 8, con los botones Hecho, 10 min, 1 hora y Detener."></td>
  </tr>
  <tr>
    <td align="center">Hoy</td>
    <td align="center">Calendario</td>
    <td align="center">Horario semanal</td>
    <td align="center">Alarma</td>
  </tr>
  <tr>
    <td width="25%"><img src="docs/readme/proyectos.png" alt="Proyectos: cuatro proyectos, 16 tareas pendientes y una barra con la carga de cada uno."></td>
    <td width="25%"><img src="docs/readme/rutinas.png" alt="Rutinas: dos de cuatro hechas hoy, cada una con su racha y su mapa de las últimas 20 semanas."></td>
    <td width="25%"><img src="docs/readme/widget.png" alt="Widget Hoy en la pantalla de inicio: avance del día y tareas con casilla para marcarlas."></td>
    <td width="25%"><img src="docs/readme/noche.png" alt="La pantalla Hoy con el diseño Noche: fondo oscuro y acentos turquesa."></td>
  </tr>
  <tr>
    <td align="center">Proyectos</td>
    <td align="center">Rutinas</td>
    <td align="center">Widget</td>
    <td align="center">Diseño Noche</td>
  </tr>
</table>

Son pantallas reales de la app en un emulador con Android 16, con datos de ejemplo. El GIF está armado con esas capturas; no es una grabación continua.

## Qué hace

<img src="docs/readme/funciones.svg" width="100%" alt="Qué hace Folio. Hoy: clases, tareas, eventos y rutinas del día, con un mapa de actividad de 26 semanas. Calendario: el mes con los iconos de tus proyectos y un color para cada tipo de fecha. Horario: clases por día o por semana, con huecos, cruces e intensidad horaria. Proyectos: proyectos y subproyectos con color, foto y la carga de tareas pendientes. Rutinas: hábitos por día de la semana, con racha y un mapa de 20 semanas. Avisos y alarmas: notificación o alarma, hasta seis avisos por actividad, posponer e insistir. Widgets: Hoy y Calendario en la pantalla de inicio, con casillas que se marcan ahí mismo. Copia en la nube, opcional: con cuenta de Google y Firebase, los mismos datos en varios teléfonos.">

## Tecnologías

<p>
  <img src="https://skillicons.dev/icons?i=kotlin,androidstudio,gradle,sqlite,firebase,githubactions" alt="Kotlin, Android Studio, Gradle, SQLite, Firebase y GitHub Actions">
</p>

| Capa | Qué usa |
| --- | --- |
| App | Kotlin 2.0, corrutinas y Flow. Android 7.0 (API 24) o superior. |
| Interfaz | Jetpack Compose, Material 3 y Navigation Compose, con tres diseños a elegir: Papel y hoja, Ámbar y Noche. |
| Tipografía | Plus Jakarta Sans, Nunito y Manrope, una por diseño. |
| Datos | Room sobre SQLite, con siete tablas y migraciones. DataStore para los ajustes. |
| Avisos | AlarmManager con alarmas exactas, canales de notificación y un servicio en primer plano para la alarma. |
| Widgets | App Widgets con `RemoteViews`: Hoy y Calendario. |
| Nube, opcional | Firebase Auth con cuenta de Google y Cloud Firestore, con reglas que solo dejan ver lo propio. |
| Pruebas | 8 unitarias, sobre el cálculo de los avisos, y 1 instrumentada básica. |

## Instalación y uso

Hace falta Android Studio con el SDK 36 y un JDK 17 o superior; sirve el que trae Android Studio.

```bash
git clone https://github.com/victikor-diaz/Folio.git
cd Folio
./gradlew installDebug   # en Windows: gradlew.bat installDebug
```

Con eso la app queda instalada en el teléfono o emulador conectado. También se puede abrir la carpeta en Android Studio y darle a Run. Si usas solo la terminal, indica antes dónde está el SDK con la variable `ANDROID_HOME`.

No hay que configurar nada más. La primera vez, la app carga una lista inicial de proyectos y tareas que se puede editar o borrar.

Para activar el inicio de sesión con Google y la copia en la nube, crea tu proyecto de Firebase, guarda su `google-services.json` en `app/` y vuelve a compilar. [`app/google-services.example.json`](app/google-services.example.json) muestra la forma del archivo y los pasos están en [Firebase](docs/TECNICO.md#firebase).

| Comando | Qué hace |
| --- | --- |
| `./gradlew installDebug` | Compila la app y la instala en el dispositivo conectado. |
| `./gradlew assembleDebug` | Genera el APK en `app/build/outputs/apk/debug/`. |
| `./gradlew testDebugUnitTest` | Corre las pruebas unitarias. |
| `./gradlew connectedDebugAndroidTest` | Corre la prueba instrumentada; necesita un dispositivo conectado. |
| `./gradlew signingReport` | Muestra la huella SHA-1 que pide Firebase. |

## Estructura

```
app/src/main/java/com/example/folio/
  data/             tablas, consultas y migraciones de Room, ajustes y datos iniciales
  ui/               navegación, ViewModel y editores
    screens/        una pantalla por sección: Hoy, Calendario, Horario, Proyectos, Rutinas y Ajustes
    components/     filas de agenda, mapa de actividad y piezas comunes
    theme/          colores y tipografía de los tres diseños
  notify/           cálculo de avisos, notificaciones y alarma de pantalla completa
  sync/             inicio de sesión con Google y copia en Firestore
  widget/           widgets de Hoy y Calendario
  util/             fechas y fotos
app/src/test/                  pruebas unitarias
app/src/androidTest/           prueba en el dispositivo
gradle/libs.versions.toml      versiones de las dependencias
firestore.rules                reglas de acceso a los datos
docs/                          documentación técnica, licencias e imágenes de este README
.github/workflows/             revisión en GitHub Actions
```

## Documentación técnica

[docs/TECNICO.md](docs/TECNICO.md) explica la arquitectura, qué se guarda en el teléfono, cómo se programan los avisos, los widgets, la sincronización, la configuración de Firebase y las pruebas.

La app se puede instalar y usar, pero todavía no está lista para publicarse en Google Play: el paquete `com.example.folio` es provisional y falta configurar la firma. La interfaz y la sincronización no tienen pruebas automáticas. La lista completa está en [Limitaciones y pendientes](docs/TECNICO.md#limitaciones-y-pendientes).

## Autor

Victor Díaz · [victikordiaz.dev](https://victikordiaz.dev) · [github.com/victikor-diaz](https://github.com/victikor-diaz)

## Licencia

Todos los derechos reservados. El código está publicado para leerlo como muestra de trabajo; copiarlo, modificarlo o usarlo requiere permiso escrito. El nombre Folio, el logo y la identidad visual tampoco están licenciados. Ver [LICENSE](LICENSE).

Créditos de terceros:

- [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans), de The Plus Jakarta Sans Project Authors, con licencia SIL OFL 1.1.
- [Nunito](https://github.com/googlefonts/nunito), de The Nunito Project Authors, con licencia SIL OFL 1.1.
- [Manrope](https://github.com/googlefonts/manrope), de The Manrope Project Authors, con licencia SIL OFL 1.1.
- Iconos de [Material Design](https://fonts.google.com/icons), de Google, con licencia Apache 2.0.
- Logos de las insignias de [Simple Icons](https://simpleicons.org), con licencia CC0.
