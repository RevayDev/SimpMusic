package com.maxrave.simpmusic.dj

/** Uses metadata and the actual recommendation seed only; never invents musical facts. */
internal fun djPresentation(entry: DjEntry, seed: String?, introduction: Boolean = false, topTrack: Boolean = false): String = buildString {
    if (introduction) append("Hola. Soy tu disyéi. Vamos con un mix hecho para ti. ")
    if (topTrack) {
        append("Esta está entre las canciones que más has escuchado en la plataforma. Vamos con uno de tus tops. ")
    } else if (entry.discovery && !seed.isNullOrBlank()) {
        append("Si te gusta ${seed.take(100)}, quédate por aquí. Tengo más música para ti. ")
    } else if (!entry.discovery) {
        append("Ahora volvemos a una de tus favoritas. ")
    } else append("Cambiamos de aire con el siguiente bloque. ")
    append("Ahora viene ${entry.track.title.take(140)}")
    entry.track.artists?.map { it.name }?.filter { it.isNotBlank() }?.take(3)?.joinToString(", ")
        ?.takeIf { it.isNotBlank() }?.let { append(", de $it") }
    append(". ")
    entry.track.album?.name?.takeIf { it.isNotBlank() }?.let { append("Del álbum ${it.take(100)}. ") }
    entry.track.year?.takeIf { it.matches(Regex("[12][0-9]{3}")) }?.let {
        append(if (it.toInt() <= 2010) "Viajamos a $it con este clásico. " else "Una canción de $it. ")
    }
    append("Seguimos con la música.")
}

internal class DjCadence {
    private var previous: String? = null
    private var count = 0
    fun reset() { previous = null; count = 0 }
    fun transition(id: String, interval: Int): Boolean {
        if (id == previous) return false
        previous = id
        val announce = count > 0 && count % interval == 0
        count++
        return announce
    }
}
