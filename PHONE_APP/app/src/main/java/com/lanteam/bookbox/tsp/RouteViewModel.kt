package com.lanteam.bookbox.tsp

import com.lanteam.bookbox.utils.TSP.Utility.RandomUtils
import com.lanteam.bookbox.utils.TSP.algorithms.GA
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.lanteam.bookbox.utils.TSP.problems.TSP

/** stops starts and ends with the same locker. distance is in metres, time in seconds. */
data class RouteResult(val stops: List<Locker>, val distance: Double, val time: Double)

class RouteViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = LockerRepository(app)
    val lockers = repo.loadLockers()
    private val distances by lazy { repo.loadMatrix("direct4me_razdalja.tsp") }
    private val times by lazy { repo.loadMatrix("direct4me_cas.tsp") }

    var selected by mutableStateOf(lockers.map { it.id }.toSet())
    var optimizeTime by mutableStateOf(false)
    var population by mutableStateOf("3000")
    var crossover by mutableStateOf("0.95")
    var mutation by mutableStateOf("0.1")
    var evaluations by mutableStateOf("2000000")

    var running by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var result by mutableStateOf<RouteResult?>(null)
        private set
    var finished by mutableStateOf(false) // true until the result screen has been opened

    private var ga: GA? = null
    private var cancelled = false

    fun toggle(id: Int) {
        selected = if (id in selected) selected - id else selected + id
    }

    fun start() {
        if (running) return
        val pop = population.toIntOrNull()
        val cr = crossover.toDoubleOrNull()
        val pm = mutation.toDoubleOrNull()
        val max = evaluations.toIntOrNull()
        val ids = selected.sorted()

        error = when {
            ids.size < 3 -> "Select at least 3 lockers."
            pop == null || pop !in 3..10000 -> "Population must be from 3 to 10000."
            cr == null || cr !in 0.0..1.0 -> "Crossover must be from 0 to 1."
            pm == null || pm !in 0.0..1.0 -> "Mutation must be from 0 to 1."
            cr + pm == 0.0 -> "Crossover and mutation cannot both be 0."
            max == null || max <= 0 -> "Evaluations must be a positive whole number."
            else -> null
        }
        if (error != null) return

        val useTime = optimizeTime
        val algorithm = GA(pop!!, cr!!, pm!!)
        ga = algorithm
        cancelled = false
        running = true
        progress = 0f

        viewModelScope.launch {
            val found = withContext(Dispatchers.Default) {
                val matrix = submatrix(if (useTime) times else distances, ids)
                val problem = TSP(matrix, max!!)
                val monitor = launch {
                    while (true) {
                        progress = problem.numberOfEvaluations.toFloat() / max
                        delay(300)
                    }
                }
                RandomUtils.setSeedFromTime()
                val best = algorithm.execute(problem)
                monitor.cancel()

                // index in the small matrix -> locker id; index 0 is the start
                val order = listOf(ids[0]) + best.path.map { ids[it.index] } + ids[0]
                RouteResult(
                    stops = order.map { lockers[it] },
                    distance = order.zipWithNext { a, b -> distances[a][b] }.sum(),
                    time = order.zipWithNext { a, b -> times[a][b] }.sum()
                )
            }
            running = false
            if (!cancelled) {
                result = found
                finished = true
            }
        }
    }

    fun cancel() {
        cancelled = true
        ga?.stop()
    }
}