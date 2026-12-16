[English](README.md) | **Español**

# Pocket DoJa TARO — fork no oficial de jeiorion

> **Esta no es la Pocket DoJa oficial.** Es un fork independiente y no oficial de
> [Pocket DoJa](https://github.com/shibesan-dev/Pocket_DoJa), el emulador de i-appli para Android
> creado por Shibesan. Shibesan y el proyecto original no desarrollan, revisan, respaldan ni
> ofrecen soporte para este fork.
>
> - Para la **app oficial**, sus actualizaciones, novedades, soporte y donaciones, ve al
>   [repositorio original](https://github.com/shibesan-dev/Pocket_DoJa).
> - **No reportes al proyecto original los problemas de este fork.** Si algo falla solo en este
>   fork, es responsabilidad de este fork.

## Sobre este fork

Este fork se centra en mejoras de comodidad y calidad de vida: una interfaz coherente, controles
más flexibles, una importación más sencilla y una biblioteca más ordenada. Sigue al proyecto
original y añade sus propios cambios encima.

Los cambios de este fork se hicieron con ayuda de IA.

**Pruebas hasta ahora:** cada cambio se ha probado solo de forma local, en el teléfono del
responsable del fork (un Samsung Galaxy S21) y con los juegos de su propia biblioteca. No los han
probado otros usuarios ni se han probado en otros dispositivos, así que puede haber problemas que
todavía no se han encontrado; si encuentras alguno, repórtalo.

## Descarga

Las versiones de este fork se publican en los
[Releases](https://github.com/jeiorion/Pocket_DoJa/releases) de este repositorio.

| | Pocket DoJa oficial | Este fork |
|:---|:---|:---|
| Dónde conseguirla | [shibesan-dev/Pocket_DoJa](https://github.com/shibesan-dev/Pocket_DoJa/releases) | [jeiorion/Pocket_DoJa](https://github.com/jeiorion/Pocket_DoJa/releases) |
| Paquete de Android | `com.shibesan.pocketdoja` | `com.taro.pocketdoja` |
| Nombres de versión | `1.3.0a`, … | `1.3.0a-mod.1`, `1.3.0a-mod.2`, … |
| Firmada por | Shibesan | la clave propia de este fork |

Como el paquete es distinto, **este fork se instala junto a la app oficial en lugar de
reemplazarla**. Las dos apps no comparten juegos, partidas ni ajustes: importa tus juegos de nuevo
en el fork. Las actualizaciones de este fork se instalan encima de las versiones anteriores del
fork y conservan tus datos.

## Capturas de pantalla

Tomadas en el teléfono del responsable del fork, con la app en inglés. El juego que aparece es Katamari Damacy-kun.

<table>
<tr><td align="center"><img src="docs/screenshots/library.png" width="240" alt="Biblioteca con &quot;Seguir jugando&quot; y el índice para saltar"><br><sub>Biblioteca con "Seguir jugando" y el índice para saltar</sub></td><td align="center"><img src="docs/screenshots/by_phone.png" width="240" alt="Pestaña &quot;Por móvil&quot;, agrupada por generación de teléfono"><br><sub>Pestaña "Por móvil", agrupada por generación de teléfono</sub></td><td align="center"><img src="docs/screenshots/import.png" width="240" alt="Explorador de carpetas para importar"><br><sub>Explorador de carpetas para importar</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/controls.png" width="240" alt="Ajustes de controles"><br><sub>Ajustes de controles</sub></td><td align="center"><img src="docs/screenshots/storage.png" width="240" alt="Uso de almacenamiento por juego"><br><sub>Uso de almacenamiento por juego</sub></td><td align="center"><img src="docs/screenshots/settings.png" width="240" alt="Ajustes por categorías"><br><sub>Ajustes por categorías</sub></td></tr>
</table>

**Esquemas de controles**

<table>
<tr><td align="center"><img src="docs/screenshots/game_skin.png" width="240" alt="Carcasa de móvil"><br><sub>Carcasa de móvil</sub></td><td align="center"><img src="docs/screenshots/game_classic.png" width="240" alt="Móvil clásico"><br><sub>Móvil clásico</sub></td><td align="center"><img src="docs/screenshots/game_console.png" width="240" alt="Consola"><br><sub>Consola</sub></td></tr>
</table>

<table>
<tr><td align="center"><img src="docs/screenshots/game_skin_land.png" width="400" alt="Carcasa de móvil, en horizontal"><br><sub>Carcasa de móvil, en horizontal</sub></td><td align="center"><img src="docs/screenshots/game_classic_land.png" width="400" alt="Móvil clásico, en horizontal"><br><sub>Móvil clásico, en horizontal</sub></td></tr>
<tr><td align="center"><img src="docs/screenshots/game_console_land.png" width="400" alt="Consola, en horizontal, botones Keitai translúcidos"><br><sub>Consola, en horizontal, botones Keitai translúcidos</sub></td><td align="center"><img src="docs/screenshots/library_land.png" width="400" alt="Biblioteca, en horizontal"><br><sub>Biblioteca, en horizontal</sub></td></tr>
</table>

<table>
<tr><td align="center"><img src="docs/screenshots/lcd_filter.png" width="240" alt="Filtro &quot;LCD de móvil&quot;, de cerca"><br><sub>Filtro "LCD de móvil", de cerca</sub></td><td align="center"><img src="docs/screenshots/game_menu.png" width="240" alt="Menú del emulador durante el juego"><br><sub>Menú del emulador durante el juego</sub></td></tr>
</table>

## Qué añade este fork

Todo lo siguiente existe solo en este fork; no forma parte de la app oficial. Cada punto se
probó de forma local en un solo teléfono, como se explica arriba.

**Aspecto y ajustes**
- Un mismo aspecto en toda la app, tomado de la biblioteca: cada pantalla y cada cuadro de diálogo siguen el tema elegido (con una versión oscura para Flow Midnight).
- Ajustes rediseñados por categorías (Pantalla, Controles, Tema, Sistema, Almacenamiento), con interruptores, deslizadores y selectores en hojas inferiores, pensados para usarse también con una cruceta. Los cambios se guardan al salir.
- Pantalla de temas con vista previa en vivo de cada tema.

**Controles**
- Esquemas de controles: *Carcasa de móvil* (la carcasa original del teléfono, predeterminado), *Móvil clásico* (un teclado más holgado) y *Consola*, cada uno con su acomodo para vertical y horizontal.
- Crea tus propios esquemas: en el editor de botones puedes mover y cambiar de tamaño la cruceta, las teclas numéricas, las teclas suaves y la propia pantalla del juego. Cada orientación guarda su propio acomodo. Elige un esquema por juego desde el menú del juego, o define uno predeterminado, renómbralos y elimínalos en Ajustes.
- Botones de mando (esquema Consola): el esquema empieza con el botón de cambio y un botón de Selección. En el editor añades más botones redondos libres y asignas a cada uno una tecla del teléfono, como el 0 o Selección, para las teclas que más usa un juego. Un botón de cambio alterna entre esos botones y el teclado completo, para menús y para escribir nombres. Mientras se ven los botones, la cruceta no tiene centro, así que Selección es un botón aparte. En el editor, *Mando/Teclado* coloca cada conjunto por separado y *Girar* muestra la otra orientación sin girar el teléfono.
- Mandos físicos: las teclas sin asignar en Asignar teclas usan valores por defecto: la cruceta y el stick mueven, A es Selección, B es Clear, Start es la tecla suave izquierda y Select la derecha. Con *Controles en horizontal* activado, la cruceta del mando gira igual que la de la pantalla.
- Controles en horizontal: un switch por juego en el menú del juego, para los juegos que se juegan con el teléfono de lado (como Ridge Racers). La pantalla se dibuja de lado y la cruceta gira con ella.
- Los botones SOFT1/SOFT2 muestran los textos que pone el juego (por ejemplo "Menu" o "Exit"), como la franja de etiquetas de un teléfono real. Los textos japoneses más comunes (como 終了 o 戻る) se muestran en el idioma de la app; se puede desactivar en Ajustes → Controles.
- Botones en pantalla al estilo de un móvil japonés de tapa ("Keitai"): teclas perla con relieve que se hunden al pulsarlas, letras bajo los números y una cruceta redonda. También hay una versión translúcida, y el aspecto original sigue disponible, en Ajustes → Controles → Estilo de los botones.
- Cruceta táctil redonda con diagonales, opacidad de los botones ajustable y opción para ocultar la cruceta en horizontal cuando no se usa.

**Pantalla**
- Orientación automática que gira con el dispositivo (respetando el bloqueo de rotación del sistema); la vertical invertida y la horizontal invertida ya funcionan.
- Modo inmersivo que oculta las barras del sistema.
- Botón de captura de pantalla en el menú del juego.
- Filtro "LCD de móvil": el aspecto de una pantalla de móvil de la época, con una rejilla de píxeles que sigue la resolución del juego, subpíxeles RGB y los colores de esos paneles.

**Importación y biblioteca**
- Explorador de carpetas a pantalla completa: atajos a almacenamiento interno, tarjeta SD, Descargas y la última carpeta importada; ruta que se puede tocar; cada carpeta indica cuántos juegos tiene; Atrás sube una carpeta.
- Al importar una carpeta se encuentran los juegos de todas sus subcarpetas, con el avance en pantalla y un resumen final de lo importado, lo omitido y lo que falló.
- Pestañas en la biblioteca: Recientes, Favoritos, Todos y Por móvil, con una fila "Seguir jugando" y un índice a la derecha para saltar (A–Z, kana, kanji o serie de teléfono). Con un mando, L1/R1 deberían cambiar de pestaña y L2/R2 saltar entre secciones (aún sin probar con un mando real).
- "Por móvil" agrupa los juegos por generación de teléfono (DoJa 1 / 503i … DoJa 5.1 / 905i-906i, i-appli Star), detectada con los datos de cada juego o la carpeta de donde vino, o elegida a mano.
- Pensada para bibliotecas grandes (probada con unos 3,500 juegos): la biblioteca carga solo lo que está en pantalla, recuerda lo que ya leyó y vuelve a abrirse sin leerlo todo de nuevo.
- Al importar se conservan todos los juegos aunque vengan de colecciones distintas con el mismo nombre de archivo.
- Nombres de los juegos en inglés o romaji: los juegos de la colección "Fully-Working i-Appli" de Keitai Archive reciben los títulos del propio archivo (con la versión, como "Patched" o "F-09C Version"); en los demás nombres japoneses se romaniza el kana. La búsqueda encuentra los juegos por cualquiera de esos nombres.
- Favoritos, tiempo de juego, opciones de orden y accesos directos en la pantalla de inicio.

**Almacenamiento**
- Pantalla de uso de almacenamiento: espacio por juego (juego, partida, caché, datos de SD), carpetas sobrantes y acciones para liberar espacio.
- Menos espacio ocupado: el registro de depuración tiene un límite, las copias de las partidas se comprimen, se limpian los archivos temporales y se quitó una biblioteca de compilación que no se usaba (el APK es alrededor de un 40% más pequeño).

**Compatibilidad de juegos**
- Arrancan más juegos i-appli Star: se añadieron unas 40 clases y métodos de Star que faltaban (temporizadores, matemáticas 3D, acceso a archivos, correo, carpeta de imágenes, excepciones), y Bluetooth se declara no disponible en lugar de detener el juego. Se probaron Taisen Puzzle Bobble, Dokodemo Chocobo 2, Famista Wireless y Power Smash, que llegan a su título o primera pantalla.
- Dos arreglos de 3D: los sprites de puntos tienen espacio para todos sus valores (el lanzador de Puzzle Bobble), e invertir una matriz que no tiene inversa ya no detiene el juego (Katamari Damacy Mobile ya carga sus niveles).
- Incorpora el trabajo más reciente del motor openDoJa (hasta openDoJa 0.2.6): el motor de sonido MLD/FueTrek renovado (la música, como la de Katamari, suena más parecida a los teléfonos), el motor 3D Eruption (Sonic Golf DX 3D ya se juega) y muchas más clases de i-appli Star. Se dejaron fuera las partes que solo tienen sentido en un ordenador o que moverían las partidas guardadas.
- Sensores de movimiento: los juegos leen el acelerómetro y el giroscopio del teléfono. Los juegos que se controlaban moviendo la imagen de la cámara (la serie 直感 "Chokkan", Touch DE Bowling, Ridge Racers, Kororinpa y otros) siguen ahora el movimiento del propio teléfono. Katamari Damacy Mobile se probó inclinando el teléfono (se completó una partida); los juegos que usaban la cámara aún no se han probado.
- Los juegos i-appli Star vuelven a dibujar los sprites con su transparencia (sin cuadros negros en los menús de Katamari) y pueden copiar la pantalla a una textura para efectos como el desenfoque.
- Pantallas táctiles de i-appli Star: los juegos que piden el panel táctil o el puntero reciben los toques en la pantalla.
- Un juego que se cierra solo vuelve a la biblioteca en lugar de dejar la pantalla en negro.

## Reportar problemas de este fork

Reporta los problemas de este fork en los
[Issues](https://github.com/jeiorion/Pocket_DoJa/issues) de este repositorio, y **no** los envíes al
proyecto original. Primero comprueba si el mismo problema ocurre en la app oficial: si ocurre,
corresponde al proyecto original; si solo ocurre aquí, corresponde a este fork.

Al describir un problema, incluye el título del juego, qué hiciste, qué pasó, el modelo de tu
dispositivo y la versión de Android y, si puedes, una captura de pantalla y el archivo de registro.

**Cómo obtener el archivo de registro:** activa el registro en Ajustes, abre el juego que falla y
desactiva el registro. El archivo se guarda en `Android/data/com.taro.pocketdoja/`.

Las listas de compatibilidad de juegos, como el
[registro de compatibilidad](https://github.com/shibesan-dev/Pocket_DoJa/wiki) del proyecto
original (en inglés), describen la app oficial; en este fork los resultados pueden variar.

## Compilación

Requisitos: Android SDK (compileSdk 34, minSdk 24), JDK 17 o superior y el wrapper de Gradle
incluido.

```bash
./gradlew :app:assembleDebug
```

En Windows:

```bat
gradlew.bat :app:assembleDebug
```

Las versiones release necesitan una configuración de firma guardada fuera del proyecto (consulta
`app/build.gradle`).

## Estructura del proyecto

- `app/` — Módulo de la aplicación Android
- `opendoja/` — Host/runtime de OpenDoJa (Java)
- `dexlib/` — Utilidades DEX
- `public/` — Temas y recursos (los archivos de juegos *no* se distribuyen)
- `configs/` — Configuración del runtime

## Basado en

Este fork se construye sobre el trabajo de otras personas; todo el mérito del emulador en sí es
suyo.

- **Pocket DoJa**, de Shibesan (alias DominicTei) — la app de Android en la que se basa este fork:
  https://github.com/shibesan-dev/Pocket_DoJa
- **OpenDoJa** — el proyecto de emulador original: https://github.com/GrenderG/openDoJa
- **Wandering Hunter (流浪的猎人)** — el port original para Android.
- Más información y recursos relacionados: https://keitaiarchive.org/
- **Keitai Archive** — los títulos en inglés y romaji salen de los nombres de carpeta de su colección
  "Fully-Working i-Appli": https://keitaiarchive.org/

Los temas, el arte y la marca originales de Pocket DoJa pertenecen a su desarrollador. "Pocket
DoJa" es el nombre del proyecto original; este fork, Pocket DoJa TARO, lo conserva en su nombre
solo para indicar en qué se basa.

## Descargo de responsabilidad

Este fork no proporciona ni distribuye archivos de juegos. Los usuarios son responsables de obtener
sus propios archivos y de asegurarse de que su uso cumpla con las leyes y los derechos de autor
aplicables. No está afiliado ni respaldado por NTT DOCOMO, ni por los desarrolladores o editores de
los juegos. Todas las marcas pertenecen a sus respectivos dueños.

## Licencia

Al igual que Pocket DoJa y OpenDoJa, este fork se distribuye bajo la GNU GPLv3. Los componentes de
terceros siguen sujetos a sus propias licencias (consulta `THIRD-PARTY-NOTICES.md`).
