# TestHandcuffs

Mod multijugador para Minecraft Java Edition 1.20.1, Forge 47.4.28 y Java 17. Esta variante usa GeckoLib 4.8.6. El identificador del mod es `testhandcuffs`.

## Instalación

Instala Forge 1.20.1 en el servidor y en todos los clientes. Instala GeckoLib 4.8.6 para Forge 1.20.1 en el servidor y en todos los clientes. Copia `build/libs/testhandcuffs-1.0.0-geckolib.jar` a la carpeta `mods` de cada instalación. El JAR incluye los recursos y usa Mixin, que ya viene con Forge. [Descargas de Forge para 1.20.1](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html)

## Controles

| Acción | Control |
| --- | --- |
| Esposar con las manos delante | Clic derecho en la parte delantera del otro jugador con las esposas |
| Esposar con las manos detrás | Clic derecho en la parte trasera del otro jugador con las esposas |
| Cambiar la posición de las esposas | El jugador que las puso hace clic derecho en el lado opuesto del mismo jugador |
| Sacar la cuerda y arrastrar | Shift + clic derecho sobre un jugador esposado; al alejarte más de 5 bloques, lo arrastras |
| Atar dos jugadores entre sí | Mientras tienes la cuerda, Shift + clic derecho sobre otro jugador. El primero arrastra al segundo |
| Esposarte | Con las esposas en mano, haz Shift + clic derecho al aire para esposarte las manos por delante |
| Atarte a otro jugador | Despu?s de esposarte, haz Shift + clic derecho sobre otro jugador con las esposas en mano. Ese jugador tira de ti al alejarse |
| Soltar la cuerda que llevas | Shift + clic derecho otra vez sobre el jugador esposado |
| Quitarte las esposas | Clic derecho al aire con la llave en mano |
| Liberar | Clic derecho con la llave sobre un jugador esposado o uno de los extremos de la cuerda |

Las esposas y la llave son reutilizables. La pestaña creativa **TestHandcuffs** contiene ambos objetos.

El jugador esposado puede caminar y mirar. Puedes usar las esposas para atarte a otro jugador si te esposaste t? mismo. El servidor bloquea ataques, rotura de bloques, uso de objetos, interacción con bloques y entidades, recogida y manipulación de objetos del inventario. Un jugador puede estar en una sola cuerda a la vez; quien pone las esposas puede esposar a varios jugadores. Se necesita el alcance de interacción normal y una línea de visión para aplicar, cambiar o quitar las esposas y para usar la cuerda.

La cuerda solo aparece cuando se saca o se ata entre dos jugadores. Empieza a tirar al superar 5 bloques. A más de 7 bloques el servidor también corrige la posición respetando las colisiones. El enlace se suelta si la distancia supera 24 bloques de golpe o sigue por encima de 7 durante 100 ticks consecutivos. También se suelta al morir, desconectarse, entrar en modo espectador o cambiar de dimensión cualquiera de sus extremos. Los estados de esposas y cuerda duran lo que dure la sesión del servidor.

## Compilación y desarrollo

Abre la carpeta raíz como proyecto Gradle en IntelliJ IDEA y elige un JDK 17 como JVM de Gradle. El wrapper fija la versión de Gradle. Las tareas `genIntellijRuns`, `runClient` y `runServer` generan configuraciones del IDE o abren las instancias de desarrollo. El servidor de desarrollo utiliza `run/server` y requiere aceptar el EULA de Minecraft allí.

```powershell
.\gradlew.bat build -x test
```

En Linux o macOS, usa `sh ./gradlew build -x test`. El JAR reobfuscado queda en `build/libs/testhandcuffs-1.0.0-geckolib.jar`. [Documentación de desarrollo de Forge](https://docs.minecraftforge.net/en/1.20.1/gettingstarted/)

## Modelos y animación

Los originales están en `blockbench/`. `handcuffs.bbmodel` aporta los cubos, la jerarquía, los UV, la textura embebida de 32 × 32 y la pose de apertura de las bisagras. El ítem muestra ese modelo completo convertido a OBJ. En el jugador, cada anilla cerrada se ajusta al hueso del brazo y la cuerda se dibuja entre ambos jugadores. Cada pose de `handcuffanim.bbmodel` tiene una sola clave por brazo. Se aplica al modelo normal de la skin, incluidas las mangas y los brazos de tipo slim. Las anillas y la pose se ven en tercera persona. Las capas de armadura gruesas pueden cubrir parte de las anillas.

Los recursos generados desde Blockbench ya están en `src/main/resources`. Para regenerar el modelo OBJ, la textura de las esposas y la geometría de las anillas después de editar los modelos originales, ejecuta `python tools/convert_blockbench.py` con Python 3.10 o posterior desde la raíz. La textura de la llave se mantiene por separado.
