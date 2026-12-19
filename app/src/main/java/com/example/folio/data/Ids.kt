package com.example.folio.data

import kotlin.random.Random

/**
 * Id al azar, para que dos celulares sin conexión no choquen al sincronizar.
 * Es menor a 1.000.000 porque hace parte del requestCode de los avisos.
 */
fun newId(taken: Collection<Long>): Long {
    val used = taken.toHashSet()
    while (true) {
        val id = Random.nextLong(1, 1_000_000)
        if (id !in used) return id
    }
}
