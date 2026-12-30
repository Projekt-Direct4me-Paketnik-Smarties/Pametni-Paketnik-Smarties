package com.lanteam.bookbox.tsp

import android.content.Context
import com.lanteam.bookbox.model.Location
import com.lanteam.bookbox.utils.TSP.problems.TSP

data class Locker(val id: Int, val city: String, val address: String, val location: Location)

class LockerRepository(private val context: Context) {
    fun loadLockers(): List<Locker> =
        context.assets.open("koordinate.csv").bufferedReader().useLines { lines ->
            lines.drop(1).filter { it.isNotBlank() }.map {
                val v = it.split(",")
                Locker(v[0].toInt(), v[1], v[2], Location(v[6].toDouble(), v[7].toDouble()))
            }.toList()
        }

    fun loadMatrix(file: String): Array<DoubleArray> =
        TSP(context.assets.open(file), 0).weights
}

fun submatrix(full: Array<DoubleArray>, ids: List<Int>) =
    Array(ids.size) { i -> DoubleArray(ids.size) { j -> full[ids[i]][ids[j]] } }