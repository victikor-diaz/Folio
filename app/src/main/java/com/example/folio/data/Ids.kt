package com.example.folio.data

import kotlin.random.Random

/**
 * Id para un elemento nuevo. Al azar (y no autoincremental) para que dos celulares que crean
 * algo sin conexión no choquen al sincronizar. Menor a 1.000.000 porque los avisos usan
 * `id % 1_000_000` como parte de su requestCode.
 */
fun newId(taken: Collection<Long>): Long {
    val used = taken.toHashSet()
    while (true) {
        val id = Random.nextLong(1, 1_000_000)
        if (id !in used) return id
    }
}
